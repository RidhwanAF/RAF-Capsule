package com.raf.capsuleos.domain.repository

import com.raf.capsuleos.domain.model.MarketKlinePoint
import com.raf.capsuleos.domain.model.MarketTickerSnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * Streams free public Binance spot market prices over WebSocket only when explicitly enabled
 * and subscribed with at least one symbol.
 */
interface MarketTickerRepository {
    /** Latest ticker snapshots keyed by uppercase spot symbol (e.g. `BTCUSDT`). */
    val snapshots: StateFlow<Map<String, MarketTickerSnapshot>>

    /** True while the WebSocket stream is actively open and connected. */
    val isConnected: StateFlow<Boolean>

    /**
     * Enables or disables live WebSocket streaming for [symbols] (max 5).
     * When [enabled] is false or [symbols] is empty, any active socket MUST close immediately.
     */
    fun setSubscription(enabled: Boolean, symbols: List<String>)

    /**
     * Fetches recent 1-minute candlestick points on demand for the interactive chart in State 3.
     */
    suspend fun fetchKlines(symbol: String, limit: Int = 60): Result<List<MarketKlinePoint>>
}
