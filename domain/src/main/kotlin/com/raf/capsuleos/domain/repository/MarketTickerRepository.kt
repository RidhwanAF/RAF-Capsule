package com.raf.capsuleos.domain.repository

import com.raf.capsuleos.domain.model.MarketKlinePoint
import com.raf.capsuleos.domain.model.MarketSymbolValidationResult
import com.raf.capsuleos.domain.model.MarketTickerSnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * Streams free public market prices (Binance WebSocket for crypto + Yahoo Finance polling for
 * metals, US stocks, indices, and FX) only when explicitly enabled and subscribed with at least
 * one symbol.
 */
interface MarketTickerRepository {
    /** Latest ticker snapshots keyed by canonical uppercase symbol (e.g. `BTCUSDT`, `GC=F`, `AAPL`). */
    val snapshots: StateFlow<Map<String, MarketTickerSnapshot>>

    /** True while at least one live market feed (Binance WS or Yahoo poll) is active. */
    val isConnected: StateFlow<Boolean>

    /**
     * Enables or disables live market streaming/polling for [symbols] (max 10).
     * When [enabled] is false or [symbols] is empty, any active socket and poll job MUST close immediately.
     */
    fun setSubscription(enabled: Boolean, symbols: List<String>)

    /**
     * Fetches recent candlestick points on demand for the interactive chart in State 3.
     */
    suspend fun fetchKlines(symbol: String, limit: Int = 60): Result<List<MarketKlinePoint>>

    /**
     * Verifies [rawInput] against live Binance/Yahoo public endpoints before adding it to the watchlist.
     */
    suspend fun validateSymbol(rawInput: String): MarketSymbolValidationResult
}
