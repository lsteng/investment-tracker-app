package com.example.domain.model

import com.example.data.local.EtfHoldingEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class HoldingSummary(
    val symbol: String,
    val name: String,
    val category: String,
    val manualPrice: Double,
    val priceUpdatedAt: Long,
    val isSample: Boolean,
    val note: String,
    val shares: Double,
    val averageCost: Double,
    val totalCost: Double,
    val marketValue: Double,
    val unrealizedPnl: Double,
    val returnRate: Double,
    val totalDividends: Double,
    val realizedPnl: Double,
    val weightPercent: Double,
    val transactionCount: Int
)

data class PortfolioSummary(
    val holdings: List<HoldingSummary> = emptyList(),
    val totalMarketValue: Double = 0.0,
    val totalCost: Double = 0.0,
    val totalUnrealizedPnl: Double = 0.0,
    val totalReturnRate: Double = 0.0,
    val totalDividends: Double = 0.0,
    val totalRealizedPnl: Double = 0.0,
    val currentYearMonth: String = currentYearMonthString(),
    val hasDcaPlan: Boolean = false,
    val currentMonthInvested: Double = 0.0,
    val monthlyTargetAmount: Double = 0.0,
    val monthlyProgressRatio: Float = 0f,
    val hasSampleData: Boolean = false,
    val topHoldingSymbol: String = "",
    val topHoldingWeight: Double = 0.0,
    val highDividendWeight: Double = 0.0,
    val marketCapWeight: Double = 0.0,
    val uncategorizedWeight: Double = 0.0,
    val categoryBreakdown: List<Pair<String, Double>> = emptyList(),
    val hhiConcentration: Double = 0.0
)

/**
 * Shared predicate identifying opening/initial position imports by transaction note.
 * Applies retroactively to already-saved transactions without requiring re-import.
 */
fun TransactionEntity.isInitialPositionImport(): Boolean {
    val trimmed = note.trim()
    return trimmed.contains("期初持股匯入") || trimmed.contains("期初")
}

/**
 * Shared predicate determining whether a transaction counts toward monthly DCA contributions,
 * achievement rate, monthly DCA history charts, and AI DCA discipline reviews.
 */
fun TransactionEntity.isCountedInMonthlyDca(): Boolean {
    return type.equals(TransactionType.BUY, ignoreCase = true) && !isInitialPositionImport()
}

data class MonthlyDcaChartPoint(
    val yearMonth: String,
    val label: String,
    val monthlyAmount: Double,
    val cumulativeAmount: Double,
    val targetAmount: Double
)

fun currentYearMonthString(): String {
    return SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
}

fun todayIsoDateString(): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}

object TaiwanEtfCatalog {
    data class KnownEtf(val symbol: String, val name: String, val category: String, val defaultPrice: Double)

    val popularEtfs = listOf(
        KnownEtf("0050", "元大台灣50", "市值型", 196.5),
        KnownEtf("006208", "富邦台50", "市值型", 114.2),
        KnownEtf("0056", "元大高股息", "高股息", 37.8),
        KnownEtf("00878", "國泰永續高股息", "高股息", 22.9),
        KnownEtf("00919", "群益台灣精選高息", "高股息", 24.1),
        KnownEtf("00713", "元大台灣高息低波", "高股息", 55.6),
        KnownEtf("00929", "復華台灣科技優息", "高股息", 18.8),
        KnownEtf("00679B", "元大美債20年", "債券型", 30.2),
        KnownEtf("00757", "統一FANG+", "主題型", 95.4),
        KnownEtf("00850", "元大臺灣ESG永續", "市值型", 45.2)
    )

    val categories = listOf("市值型", "高股息", "債券型", "主題型", "其他")

    fun findBySymbol(symbol: String): KnownEtf? {
        val norm = symbol.trim().uppercase()
        return popularEtfs.firstOrNull { it.symbol.equals(norm, ignoreCase = true) }
    }
}

object PortfolioCalculator {

    fun calculate(
        holdings: List<EtfHoldingEntity>,
        transactions: List<TransactionEntity>,
        hasDcaPlan: Boolean,
        monthlyTargetAmount: Double,
        currentYearMonth: String = currentYearMonthString()
    ): PortfolioSummary {
        val txBySymbol = transactions.groupBy { it.symbol.trim().uppercase() }
        val holdingMap = holdings.associateBy { it.symbol.trim().uppercase() }
        val allSymbols = (holdingMap.keys + txBySymbol.keys).toSortedSet()

        val rawHoldings = allSymbols.mapNotNull { symbol ->
            val entity = holdingMap[symbol]
            val symbolTxs = txBySymbol[symbol].orEmpty()
                .sortedWith(compareBy<TransactionEntity> { it.date }.thenBy { it.id })

            if (entity == null && symbolTxs.isEmpty()) return@mapNotNull null

            var heldShares = 0.0
            var totalCostBasis = 0.0
            var totalDividends = 0.0
            var realizedPnl = 0.0

            for (tx in symbolTxs) {
                when (tx.type.uppercase()) {
                    TransactionType.BUY -> {
                        val buyTotal = tx.shares * tx.price + tx.fee
                        heldShares += tx.shares
                        totalCostBasis += buyTotal
                    }
                    TransactionType.SELL -> {
                        if (heldShares > 0.0 && tx.shares > 0.0) {
                            val sold = tx.shares.coerceAtMost(heldShares)
                            val avgCost = totalCostBasis / heldShares
                            val proceeds = sold * tx.price - tx.fee
                            realizedPnl += (proceeds - avgCost * sold)
                            heldShares -= sold
                            totalCostBasis = (totalCostBasis - avgCost * sold).coerceAtLeast(0.0)
                            if (abs(heldShares) < 1e-6) {
                                heldShares = 0.0
                                totalCostBasis = 0.0
                            }
                        }
                    }
                    TransactionType.DIVIDEND -> {
                        val cash = (tx.shares * tx.price - tx.fee).coerceAtLeast(0.0)
                        totalDividends += cash
                    }
                }
            }

            val latestTx = symbolTxs.lastOrNull()
            val known = TaiwanEtfCatalog.findBySymbol(symbol)
            val displayName = entity?.name?.takeIf { it.isNotBlank() }
                ?: latestTx?.name?.takeIf { it.isNotBlank() }
                ?: known?.name
                ?: symbol
            val category = entity?.category ?: known?.category ?: "其他"
            val manualPrice = entity?.manualPrice?.takeIf { it > 0.0 }
                ?: symbolTxs.lastOrNull { it.type != TransactionType.DIVIDEND && it.price > 0.0 }?.price
                ?: known?.defaultPrice
                ?: 0.0

            val averageCost = if (heldShares > 0.0) totalCostBasis / heldShares else 0.0
            val marketValue = heldShares * manualPrice
            val unrealizedPnl = marketValue - totalCostBasis
            val returnRate = if (totalCostBasis > 0.0) (unrealizedPnl / totalCostBasis) * 100.0 else 0.0

            HoldingSummary(
                symbol = symbol,
                name = displayName,
                category = category,
                manualPrice = manualPrice,
                priceUpdatedAt = entity?.priceUpdatedAt ?: System.currentTimeMillis(),
                isSample = entity?.isSample ?: symbolTxs.any { it.isSample },
                note = entity?.note ?: "",
                shares = heldShares,
                averageCost = averageCost,
                totalCost = totalCostBasis,
                marketValue = marketValue,
                unrealizedPnl = unrealizedPnl,
                returnRate = returnRate,
                totalDividends = totalDividends,
                realizedPnl = realizedPnl,
                weightPercent = 0.0,
                transactionCount = symbolTxs.size
            )
        }

        val totalMarketValue = rawHoldings.sumOf { it.marketValue }
        val totalCost = rawHoldings.sumOf { it.totalCost }
        val totalUnrealizedPnl = totalMarketValue - totalCost
        val totalReturnRate = if (totalCost > 0.0) (totalUnrealizedPnl / totalCost) * 100.0 else 0.0
        val totalDividends = rawHoldings.sumOf { it.totalDividends }
        val totalRealizedPnl = rawHoldings.sumOf { it.realizedPnl }

        val weightedHoldings = rawHoldings
            .map { h ->
                val weight = if (totalMarketValue > 0.0) (h.marketValue / totalMarketValue) * 100.0 else 0.0
                h.copy(weightPercent = weight)
            }
            .sortedWith(compareByDescending<HoldingSummary> { it.marketValue }.thenBy { it.symbol })

        val effectiveHasDcaPlan = hasDcaPlan && monthlyTargetAmount > 0.0
        val effectiveMonthlyTarget = if (effectiveHasDcaPlan) monthlyTargetAmount else 0.0

        val currentMonthInvested = transactions
            .filter { it.isCountedInMonthlyDca() && !it.isSample && it.date.startsWith(currentYearMonth) }
            .sumOf { it.shares * it.price + it.fee }

        val progress = if (effectiveHasDcaPlan && effectiveMonthlyTarget > 0.0) {
            (currentMonthInvested / effectiveMonthlyTarget).toFloat().coerceIn(0f, 1.5f)
        } else 0f

        val topHolding = weightedHoldings.maxByOrNull { it.weightPercent }
        val mktCapWeight = weightedHoldings.filter { it.category == "市值型" }.sumOf { it.weightPercent }
        val highDivWeight = weightedHoldings.filter { it.category == "高股息" }.sumOf { it.weightPercent }
        val bondWeight = weightedHoldings.filter { it.category == "債券型" }.sumOf { it.weightPercent }
        val themeWeight = weightedHoldings.filter { it.category == "主題型" }.sumOf { it.weightPercent }
        val uncategorizedWeight = weightedHoldings.filter {
            it.category.isBlank() || it.category == "其他" || it.category == "未分類"
        }.sumOf { it.weightPercent }

        val categoryBreakdown = buildList {
            if (mktCapWeight > 0.05) add("市值型" to mktCapWeight)
            if (highDivWeight > 0.05) add("高股息" to highDivWeight)
            if (bondWeight > 0.05) add("債券型" to bondWeight)
            if (themeWeight > 0.05) add("主題型" to themeWeight)
            if (uncategorizedWeight > 0.05) add("未分類" to uncategorizedWeight)
        }

        val hhi = weightedHoldings.sumOf { it.weightPercent * it.weightPercent }

        return PortfolioSummary(
            holdings = weightedHoldings,
            totalMarketValue = totalMarketValue,
            totalCost = totalCost,
            totalUnrealizedPnl = totalUnrealizedPnl,
            totalReturnRate = totalReturnRate,
            totalDividends = totalDividends,
            totalRealizedPnl = totalRealizedPnl,
            currentYearMonth = currentYearMonth,
            hasDcaPlan = effectiveHasDcaPlan,
            currentMonthInvested = currentMonthInvested,
            monthlyTargetAmount = effectiveMonthlyTarget,
            monthlyProgressRatio = progress,
            hasSampleData = holdings.any { it.isSample } || transactions.any { it.isSample },
            topHoldingSymbol = topHolding?.symbol ?: "",
            topHoldingWeight = topHolding?.weightPercent ?: 0.0,
            highDividendWeight = highDivWeight,
            marketCapWeight = mktCapWeight,
            uncategorizedWeight = uncategorizedWeight,
            categoryBreakdown = categoryBreakdown,
            hhiConcentration = hhi
        )
    }

    fun buildDcaChartPoints(
        transactions: List<TransactionEntity>,
        dcaRecords: List<com.example.data.local.DcaRecordEntity>,
        defaultTarget: Double
    ): List<MonthlyDcaChartPoint> {
        val monthMap = sortedMapOf<String, Double>()
        transactions
            .filter { it.isCountedInMonthlyDca() && !it.isSample && it.date.length >= 7 }
            .forEach { tx ->
                val ym = tx.date.substring(0, 7)
                monthMap[ym] = (monthMap[ym] ?: 0.0) + (tx.shares * tx.price + tx.fee)
            }

        val realRecords = dcaRecords.filter { !it.isSample }
        val recordByYm = realRecords.associateBy { it.yearMonth }
        recordByYm.forEach { (ym, rec) ->
            val existing = monthMap[ym] ?: 0.0
            if (rec.investedAmount > existing) {
                monthMap[ym] = rec.investedAmount
            }
        }

        val lastEight = monthMap.entries.toList().takeLast(8)
        var cumulative = 0.0
        return lastEight.map { (ym, amount) ->
            cumulative += amount
            val monthNum = ym.substringAfter("-", ym)
            MonthlyDcaChartPoint(
                yearMonth = ym,
                label = "${monthNum}月",
                monthlyAmount = amount,
                cumulativeAmount = cumulative,
                targetAmount = recordByYm[ym]?.targetAmount ?: defaultTarget
            )
        }
    }
}
