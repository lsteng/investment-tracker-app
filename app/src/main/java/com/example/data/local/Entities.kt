package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object TransactionType {
    const val BUY = "BUY"
    const val SELL = "SELL"
    const val DIVIDEND = "DIVIDEND"

    fun labelZh(type: String): String = when (type.uppercase()) {
        BUY -> "買進"
        SELL -> "賣出"
        DIVIDEND -> "股利"
        else -> type
    }
}

@Entity(tableName = "etf_holdings")
data class EtfHoldingEntity(
    @PrimaryKey val symbol: String,
    val name: String,
    val category: String = "市值型",
    val manualPrice: Double,
    val priceUpdatedAt: Long = System.currentTimeMillis(),
    val isSample: Boolean = false,
    val note: String = ""
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val name: String,
    val type: String,
    val date: String,
    val shares: Double,
    val price: Double,
    val fee: Double = 0.0,
    val note: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun duplicateKey(): String {
        val normSymbol = symbol.trim().uppercase()
        val normType = type.trim().uppercase()
        return "$date|$normSymbol|$normType|${"%.4f".format(java.util.Locale.US, shares)}|${"%.4f".format(java.util.Locale.US, price)}|${"%.2f".format(java.util.Locale.US, fee)}"
    }
}

@Entity(tableName = "dca_allocations")
data class DcaAllocationEntity(
    @PrimaryKey val symbol: String,
    val name: String,
    val percentage: Double
)

@Entity(tableName = "dca_records")
data class DcaRecordEntity(
    @PrimaryKey val yearMonth: String,
    val targetAmount: Double,
    val investedAmount: Double,
    val executedDate: String,
    val note: String = "",
    val isSample: Boolean = false
)
