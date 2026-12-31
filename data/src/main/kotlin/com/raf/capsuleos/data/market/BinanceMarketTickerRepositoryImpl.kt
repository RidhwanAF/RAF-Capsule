package com.raf.capsuleos.data.market

import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.MarketKlinePoint
import com.raf.capsuleos.domain.model.MarketTickerSnapshot
import com.raf.capsuleos.domain.repository.MarketTickerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Free public Binance spot market data repository.
 *
 * Guarantees:
 * - Zero API keys or private credentials.
 * - NEVER opens a WebSocket or performs REST calls when [setSubscription] is disabled or empty.
 * - Coalesces ticker UI updates at ~400 ms so Compose stays smooth and battery-friendly.
 * - Falls back seamlessly from `data-stream.binance.vision` to `stream.binance.com:9443`.
 */
@Singleton
class BinanceMarketTickerRepositoryImpl @Inject constructor(
    baseHttpClient: OkHttpClient,
) : MarketTickerRepository {

    private val wsClient: OkHttpClient = baseHttpClient.newBuilder()
        .pingInterval(20.seconds)
        .connectTimeout(10.seconds)
        .readTimeout(0.seconds)
        .build()

    private val restClient: OkHttpClient = baseHttpClient.newBuilder()
        .connectTimeout(10.seconds)
        .readTimeout(12.seconds)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshots = MutableStateFlow<Map<String, MarketTickerSnapshot>>(emptyMap())
    override val snapshots: StateFlow<Map<String, MarketTickerSnapshot>> = _snapshots.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val lock = Any()
    private var isEnabled: Boolean = false
    private var activeSymbols: List<String> = emptyList()
    private var activeSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var flushJob: Job? = null
    private var reconnectAttempt: Int = 0
    private var socketGeneration: Long = 0L

    private val pendingSnapshots = ConcurrentHashMap<String, MarketTickerSnapshot>()
    private val klineCache = ConcurrentHashMap<String, CachedKlines>()

    private data class CachedKlines(
        val fetchedAtMs: Long,
        val points: List<MarketKlinePoint>,
    )

    override fun setSubscription(enabled: Boolean, symbols: List<String>) {
        val normalized = symbols
            .map { it.trim().uppercase() }
            .filter { BinancePopularSymbols.isValidSymbol(it) }
            .distinct()
            .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)

        synchronized(lock) {
            if (!enabled || normalized.isEmpty()) {
                isEnabled = false
                activeSymbols = emptyList()
                socketGeneration++
                reconnectJob?.cancel()
                reconnectJob = null
                flushJob?.cancel()
                flushJob = null
                activeSocket?.close(1000, "Disabled")
                activeSocket = null
                reconnectAttempt = 0
                _isConnected.value = false
                return
            }

            if (isEnabled && activeSymbols == normalized && activeSocket != null) {
                return
            }

            isEnabled = true
            activeSymbols = normalized
            reconnectAttempt = 0
            pendingSnapshots.keys.retainAll(normalized.toSet())
            _snapshots.value = _snapshots.value.filterKeys { it in normalized }
            openSocketLocked(normalized)
        }
    }

    private fun openSocketLocked(symbols: List<String>) {
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.cancel()
        activeSocket = null

        val myGeneration = ++socketGeneration
        val streams = symbols.joinToString("/") { "${it.lowercase()}@miniTicker" }
        val host = if (reconnectAttempt % 2 == 0) PRIMARY_WS_HOST else FALLBACK_WS_HOST
        val request = Request.Builder()
            .url("wss://$host/stream?streams=$streams")
            .build()

        activeSocket = wsClient.newWebSocket(
            request = request,
            listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    synchronized(lock) {
                        if (myGeneration != socketGeneration || !isEnabled) {
                            webSocket.close(1000, "Stale")
                            return
                        }
                        reconnectAttempt = 0
                        _isConnected.value = true
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (myGeneration != socketGeneration) return
                    handleTickerFrame(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    handleDisconnect(myGeneration)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    handleDisconnect(myGeneration)
                }
            },
        )
    }

    private fun handleDisconnect(generation: Long) {
        synchronized(lock) {
            if (generation != socketGeneration) return
            activeSocket = null
            _isConnected.value = false
            if (!isEnabled || activeSymbols.isEmpty()) return

            val delaySec = RECONNECT_DELAYS_SEC[reconnectAttempt.coerceAtMost(RECONNECT_DELAYS_SEC.lastIndex)]
            reconnectAttempt++
            val symbolsToReconnect = activeSymbols
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(delaySec.seconds)
                synchronized(lock) {
                    if (isEnabled && activeSymbols == symbolsToReconnect && generation == socketGeneration) {
                        openSocketLocked(symbolsToReconnect)
                    }
                }
            }
        }
    }

    private fun handleTickerFrame(rawText: String) {
        val frame = runCatching {
            json.decodeFromString(BinanceCombinedStreamFrame.serializer(), rawText)
        }.getOrNull() ?: return
        val data = frame.data
        val symbol = data.symbol.trim().uppercase()
        if (symbol.isEmpty()) return
        val last = data.closePrice.toDoubleOrNull() ?: return
        val open = data.openPrice.toDoubleOrNull() ?: last
        val high = data.highPrice.toDoubleOrNull() ?: last
        val low = data.lowPrice.toDoubleOrNull() ?: last
        val vol = data.volume.toDoubleOrNull() ?: 0.0
        val changePct = if (open > 0.0) ((last - open) / open) * 100.0 else 0.0
        val (base, quote) = BinancePopularSymbols.splitSymbol(symbol)

        pendingSnapshots[symbol] = MarketTickerSnapshot(
            symbol = symbol,
            baseAsset = base,
            quoteAsset = quote,
            lastPrice = last,
            openPrice24h = open,
            highPrice24h = high,
            lowPrice24h = low,
            volume24h = vol,
            changePercent24h = changePct,
            updatedAtEpochMs = data.eventTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )
        scheduleFlush()
    }

    private fun scheduleFlush() {
        synchronized(lock) {
            if (flushJob?.isActive == true) return
            flushJob = scope.launch {
                delay(FLUSH_INTERVAL_MS.milliseconds)
                val merged = LinkedHashMap(_snapshots.value)
                merged.putAll(pendingSnapshots)
                _snapshots.value = merged
            }
        }
    }

    override suspend fun fetchKlines(symbol: String, limit: Int): Result<List<MarketKlinePoint>> =
        withContext(Dispatchers.IO) {
            val normalized = symbol.trim().uppercase()
            if (!BinancePopularSymbols.isValidSymbol(normalized)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid symbol: $symbol"))
            }
            val now = System.currentTimeMillis()
            val cached = klineCache[normalized]
            if (cached != null && now - cached.fetchedAtMs < KLINE_CACHE_TTL_MS && cached.points.isNotEmpty()) {
                return@withContext Result.success(cached.points)
            }
            val clampedLimit = limit.coerceIn(10, 120)
            val hosts = listOf(PRIMARY_REST_HOST, FALLBACK_REST_HOST)
            var lastError: Throwable? = null
            for (host in hosts) {
                val request = Request.Builder()
                    .url("https://$host/api/v3/klines?symbol=$normalized&interval=1m&limit=$clampedLimit")
                    .build()
                val attempt = runCatching {
                    restClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            error("Binance klines HTTP ${response.code}")
                        }
                        val body = response.body.string()
                        parseKlines(body)
                    }
                }
                val points = attempt.getOrNull()
                if (!points.isNullOrEmpty()) {
                    klineCache[normalized] = CachedKlines(fetchedAtMs = now, points = points)
                    return@withContext Result.success(points)
                }
                lastError = attempt.exceptionOrNull()
            }
            Result.failure(lastError ?: IllegalStateException("Unable to load klines for $normalized"))
        }

    private fun parseKlines(rawJson: String): List<MarketKlinePoint> {
        val root = json.parseToJsonElement(rawJson).jsonArray
        return root.mapNotNull { elem ->
            val row = elem as? JsonArray ?: return@mapNotNull null
            if (row.size < 5) return@mapNotNull null
            val openTime = row[0].jsonPrimitive.longOrNull ?: return@mapNotNull null
            val open = row[1].jsonPrimitive.content.toDoubleOrNull() ?: row[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val high = row[2].jsonPrimitive.content.toDoubleOrNull() ?: row[2].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val low = row[3].jsonPrimitive.content.toDoubleOrNull() ?: row[3].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val close = row[4].jsonPrimitive.content.toDoubleOrNull() ?: row[4].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            MarketKlinePoint(openTimeMs = openTime, open = open, high = high, low = low, close = close)
        }
    }

    private companion object {
        const val PRIMARY_WS_HOST = "data-stream.binance.vision"
        const val FALLBACK_WS_HOST = "stream.binance.com:9443"
        const val PRIMARY_REST_HOST = "data-api.binance.vision"
        const val FALLBACK_REST_HOST = "api.binance.com"
        const val FLUSH_INTERVAL_MS = 400L
        const val KLINE_CACHE_TTL_MS = 30_000L
        val RECONNECT_DELAYS_SEC = listOf(2L, 4L, 8L, 16L, 30L)
    }
}

@Serializable
private data class BinanceCombinedStreamFrame(
    val stream: String = "",
    val data: BinanceMiniTickerPayload = BinanceMiniTickerPayload(),
)

@Serializable
private data class BinanceMiniTickerPayload(
    @SerialName("E") val eventTimeMs: Long = 0L,
    @SerialName("s") val symbol: String = "",
    @SerialName("c") val closePrice: String = "",
    @SerialName("o") val openPrice: String = "",
    @SerialName("h") val highPrice: String = "",
    @SerialName("l") val lowPrice: String = "",
    @SerialName("v") val volume: String = "",
)
