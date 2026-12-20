package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HoldingDao {
    @Query("SELECT * FROM etf_holdings ORDER BY symbol ASC")
    fun observeAll(): Flow<List<EtfHoldingEntity>>

    @Query("SELECT * FROM etf_holdings ORDER BY symbol ASC")
    suspend fun getAllOnce(): List<EtfHoldingEntity>

    @Query("SELECT * FROM etf_holdings WHERE symbol = :symbol LIMIT 1")
    suspend fun getBySymbol(symbol: String): EtfHoldingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(holding: EtfHoldingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(holdings: List<EtfHoldingEntity>)

    @Query("UPDATE etf_holdings SET manualPrice = :price, priceUpdatedAt = :updatedAt, isSample = 0 WHERE symbol = :symbol")
    suspend fun updatePrice(symbol: String, price: Double, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM etf_holdings WHERE symbol = :symbol")
    suspend fun deleteBySymbol(symbol: String)

    @Query("DELETE FROM etf_holdings WHERE isSample = 1")
    suspend fun deleteSampleHoldings()

    @Query("DELETE FROM etf_holdings")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE symbol = :symbol ORDER BY date DESC, id DESC")
    fun observeBySymbol(symbol: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE symbol = :symbol")
    suspend fun deleteBySymbol(symbol: String)

    @Query("DELETE FROM transactions WHERE isSample = 1")
    suspend fun deleteSampleTransactions()

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface DcaDao {
    @Query("SELECT * FROM dca_allocations ORDER BY percentage DESC, symbol ASC")
    fun observeAllocations(): Flow<List<DcaAllocationEntity>>

    @Query("SELECT * FROM dca_allocations")
    suspend fun getAllocationsOnce(): List<DcaAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllocations(allocations: List<DcaAllocationEntity>)

    @Query("DELETE FROM dca_allocations")
    suspend fun clearAllocations()

    @Query("SELECT * FROM dca_records ORDER BY yearMonth DESC")
    fun observeRecords(): Flow<List<DcaRecordEntity>>

    @Query("SELECT * FROM dca_records ORDER BY yearMonth ASC")
    suspend fun getRecordsOnce(): List<DcaRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: DcaRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<DcaRecordEntity>)

    @Query("DELETE FROM dca_records WHERE yearMonth = :yearMonth")
    suspend fun deleteRecord(yearMonth: String)

    @Query("DELETE FROM dca_records WHERE isSample = 1")
    suspend fun deleteSampleRecords()

    @Query("DELETE FROM dca_records")
    suspend fun clearRecords()
}
