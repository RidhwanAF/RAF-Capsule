package com.raf.capsuleos.data.market

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.MarketCatalogEntry
import com.raf.capsuleos.domain.model.MarketCategory
import com.raf.capsuleos.domain.model.MarketDataProvider
import com.raf.capsuleos.domain.model.MarketKlinePoint
import com.raf.capsuleos.domain.model.MarketSymbolValidationResult
import com.raf.capsuleos.domain.model.MarketTickerSnapshot
import com.raf.capsuleos.domain.repository.MarketTickerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Hybrid free public market data repository combining:
 * - Binance public WebSocket miniTicker + REST 24hr seed for spot crypto pairs.
 * - Yahoo Finance public chart API polling for metals (`GC=F`, `SI=F`), US stocks, indices, and FX.
 *
 * Guarantees:
 * - Zero API keys or private credentials.
 * - NEVER opens a WebSocket or performs REST/poll calls when [setSubscription] is disabled or empty.
 * - Checks active internet capability via `ConnectivityManager` before opening sockets or polling.
 * - Coalesces ticker UI updates at 500 ms so Compose stays smooth and battery-friendly.
 * - Falls back cleanly across Binance and Yahoo public hosts.
 */
@Singleton
class BinanceMarketTickerRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    baseHttpClient: OkHttpClient,
) : MarketTickerRepository {

    private val wsClient: OkHttpClient = baseHttpClient.newBuilder()
        .pingInterval(45.seconds)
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
    private var activeBinanceSymbols: List<String> = emptyList()
    private var activeYahooSymbols: List<String> = emptyList()
    private var activeSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var seedJob: Job? = null
    private var yahooPollJob: Job? = null
    private var flushJob: Job? = null
    private var reconnectAttempt: Int = 0
    private var socketGeneration: Long = 0L
    private var yahooGeneration: Long = 0L
    private var binanceConnected: Boolean = false
    private var yahooConnected: Boolean = false

    private val pendingSnapshots = ConcurrentHashMap<String, MarketTickerSnapshot>()
    private val klineCache = ConcurrentHashMap<String, CachedKlines>()

    private data class CachedKlines(
        val fetchedAtMs: Long,
        val points: List<MarketKlinePoint>,
    )

    override fun setSubscription(enabled: Boolean, symbols: List<String>) {
        val normalized = symbols
            .map { BinancePopularSymbols.resolveAlias(it) }
            .filter { BinancePopularSymbols.isValidSymbol(it) }
            .distinct()
            .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)

        synchronized(lock) {
            if (!enabled || normalized.isEmpty()) {
                teardownLocked()
                return
            }

            if (isEnabled && activeSymbols == normalized) {
                val binanceOk = activeBinanceSymbols.isEmpty() || activeSocket != null
                val yahooOk = activeYahooSymbols.isEmpty() || yahooPollJob?.isActive == true
                if (binanceOk && yahooOk) return
            }

            val binanceSyms = normalized.filter { BinancePopularSymbols.resolveProvider(it) == MarketDataProvider.BINANCE }
            val yahooSyms = normalized.filter { BinancePopularSymbols.resolveProvider(it) == MarketDataProvider.YAHOO }

            isEnabled = true
            activeSymbols = normalized
            activeBinanceSymbols = binanceSyms
            activeYahooSymbols = yahooSyms
            reconnectAttempt = 0
            pendingSnapshots.keys.retainAll(normalized.toSet())
            _snapshots.value = _snapshots.value.filterKeys { it in normalized }

            if (binanceSyms.isNotEmpty()) {
                openSocketLocked(binanceSyms)
                startBinanceSeedLocked(binanceSyms)
            } else {
                closeBinanceLocked()
            }

            if (yahooSyms.isNotEmpty()) {
                startYahooPollLocked(yahooSyms)
            } else {
                cancelYahooLocked()
            }
            updateConnectedLocked()
        }
    }

    private fun teardownLocked() {
        isEnabled = false
        activeSymbols = emptyList()
        activeBinanceSymbols = emptyList()
        activeYahooSymbols = emptyList()
        flushJob?.cancel()
        flushJob = null
        closeBinanceLocked()
        cancelYahooLocked()
        reconnectAttempt = 0
        updateConnectedLocked()
    }

    private fun closeBinanceLocked() {
        socketGeneration++
        reconnectJob?.cancel()
        reconnectJob = null
        seedJob?.cancel()
        seedJob = null
        activeSocket?.close(1000, "Disabled")
        activeSocket = null
        binanceConnected = false
    }

    private fun cancelYahooLocked() {
        yahooGeneration++
        yahooPollJob?.cancel()
        yahooPollJob = null
        yahooConnected = false
    }

    private fun updateConnectedLocked() {
        _isConnected.value = isEnabled && (binanceConnected || yahooConnected)
    }

    private fun hasActiveInternet(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun openSocketLocked(symbols: List<String>) {
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.cancel()
        activeSocket = null

        val myGeneration = ++socketGeneration
        if (!hasActiveInternet()) {
            binanceConnected = false
            updateConnectedLocked()
            reconnectJob = scope.launch {
                delay(OFFLINE_RECHECK_SECONDS.seconds)
                synchronized(lock) {
                    if (isEnabled && activeBinanceSymbols == symbols && myGeneration == socketGeneration) {
                        openSocketLocked(symbols)
                    }
                }
            }
            return
        }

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
                        binanceConnected = true
                        updateConnectedLocked()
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

    private fun startBinanceSeedLocked(symbols: List<String>) {
        seedJob?.cancel()
        val myGeneration = socketGeneration
        seedJob = scope.launch {
            if (!hasActiveInternet()) return@launch
            for (symbol in symbols) {
                if (!isActive) return@launch
                val snapshot = fetchBinanceRestSnapshot(symbol) ?: continue
                synchronized(lock) {
                    if (!isEnabled || myGeneration != socketGeneration) return@launch
                }
                pendingSnapshots[symbol] = snapshot
                scheduleFlush()
            }
        }
    }

    private fun startYahooPollLocked(symbols: List<String>) {
        yahooPollJob?.cancel()
        val myGeneration = ++yahooGeneration
        yahooPollJob = scope.launch {
            while (isActive) {
                if (!hasActiveInternet()) {
                    synchronized(lock) {
                        if (myGeneration == yahooGeneration) {
                            yahooConnected = false
                            updateConnectedLocked()
                        }
                    }
                    delay(OFFLINE_RECHECK_SECONDS.seconds)
                    continue
                }
                var anySuccess = false
                for (symbol in symbols) {
                    if (!isActive) return@launch
                    val snapshot = fetchYahooSnapshot(symbol)
                    if (snapshot != null) {
                        anySuccess = true
                        synchronized(lock) {
                            if (!isEnabled || myGeneration != yahooGeneration) return@launch
                        }
                        pendingSnapshots[symbol] = snapshot
                    }
                }
                if (anySuccess) {
                    synchronized(lock) {
                        if (isEnabled && myGeneration == yahooGeneration) {
                            yahooConnected = true
                            updateConnectedLocked()
                        }
                    }
                    scheduleFlush()
                }
                delay(YAHOO_POLL_INTERVAL_SECONDS.seconds)
            }
        }
    }

    private fun handleDisconnect(generation: Long) {
        synchronized(lock) {
            if (generation != socketGeneration) return
            activeSocket = null
            binanceConnected = false
            updateConnectedLocked()
            if (!isEnabled || activeBinanceSymbols.isEmpty()) return

            val delaySec = if (!hasActiveInternet()) {
                OFFLINE_RECHECK_SECONDS
            } else {
                val backoff = RECONNECT_DELAYS_SEC[reconnectAttempt.coerceAtMost(RECONNECT_DELAYS_SEC.lastIndex)]
                reconnectAttempt++
                backoff
            }
            val symbolsToReconnect = activeBinanceSymbols
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(delaySec.seconds)
                synchronized(lock) {
                    if (isEnabled && activeBinanceSymbols == symbolsToReconnect && generation == socketGeneration) {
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

    override suspend fun validateSymbol(rawInput: String): MarketSymbolValidationResult =
        withContext(Dispatchers.IO) {
            val cleaned = rawInput.trim().uppercase()
            if (cleaned.isEmpty()) {
                return@withContext MarketSymbolValidationResult.Unavailable(
                    rawQuery = cleaned,
                    reason = "Symbol cannot be empty",
                )
            }
            val canonical = BinancePopularSymbols.resolveAlias(cleaned)
            if (!BinancePopularSymbols.isValidSymbol(canonical)) {
                return@withContext MarketSymbolValidationResult.Unavailable(
                    rawQuery = cleaned,
                    reason = "Invalid symbol format",
                )
            }

            val provider = BinancePopularSymbols.resolveProvider(canonical)
            if (provider == MarketDataProvider.BINANCE) {
                val snap = fetchBinanceRestSnapshot(canonical)
                if (snap != null) {
                    return@withContext MarketSymbolValidationResult.Valid(
                        entry = buildCatalogEntry(canonical, MarketDataProvider.BINANCE, snap),
                        snapshot = snap,
                    )
                }
            } else {
                val snap = fetchYahooSnapshot(canonical)
                if (snap != null) {
                    return@withContext MarketSymbolValidationResult.Valid(
                        entry = buildCatalogEntry(canonical, MarketDataProvider.YAHOO, snap),
                        snapshot = snap,
                    )
                }
                // Convenient fallback: short alphanumeric crypto tickers like BTC -> BTCUSDT
                if (canonical.length in 2..6 && canonical.all { it in 'A'..'Z' || it in '0'..'9' }) {
                    val usdtPair = "${canonical}USDT"
                    val binanceSnap = fetchBinanceRestSnapshot(usdtPair)
                    if (binanceSnap != null) {
                        return@withContext MarketSymbolValidationResult.Valid(
                            entry = buildCatalogEntry(usdtPair, MarketDataProvider.BINANCE, binanceSnap),
                            snapshot = binanceSnap,
                        )
                    }
                }
            }

            MarketSymbolValidationResult.Unavailable(
                rawQuery = cleaned,
                reason = "No live market data found for $cleaned",
            )
        }

    private fun buildCatalogEntry(
        symbol: String,
        provider: MarketDataProvider,
        snapshot: MarketTickerSnapshot,
        displayNameOverride: String? = null,
    ): MarketCatalogEntry {
        BinancePopularSymbols.findEntry(symbol)?.let { return it }
        val (base, quote) = BinancePopularSymbols.splitSymbol(symbol)
        val category = when {
            symbol.endsWith("=F") -> MarketCategory.METALS
            symbol.startsWith("^") || symbol.endsWith("=X") -> MarketCategory.INDICES_FX
            provider == MarketDataProvider.BINANCE -> MarketCategory.CRYPTO
            else -> MarketCategory.US_STOCKS
        }
        val shortLabel = BinancePopularSymbols.displayShortLabel(symbol)
        val displayName = displayNameOverride?.takeIf { it.isNotBlank() } ?: shortLabel
        return MarketCatalogEntry(
            symbol = symbol,
            baseAsset = base,
            quoteAsset = quote.ifBlank { snapshot.quoteAsset },
            displayName = displayName,
            category = category,
            provider = provider,
            shortLabel = shortLabel,
        )
    }

    override suspend fun fetchKlines(symbol: String, limit: Int): Result<List<MarketKlinePoint>> =
        withContext(Dispatchers.IO) {
            val normalized = BinancePopularSymbols.resolveAlias(symbol)
            if (!BinancePopularSymbols.isValidSymbol(normalized)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid symbol: $symbol"))
            }
            val now = System.currentTimeMillis()
            val cached = klineCache[normalized]
            if (cached != null && now - cached.fetchedAtMs < KLINE_CACHE_TTL_MS && cached.points.isNotEmpty()) {
                return@withContext Result.success(cached.points)
            }
            val clampedLimit = limit.coerceIn(10, 120)
            val provider = BinancePopularSymbols.resolveProvider(normalized)
            val result = if (provider == MarketDataProvider.BINANCE) {
                fetchBinanceKlines(normalized, clampedLimit)
            } else {
                fetchYahooKlines(normalized, clampedLimit)
            }
            result.onSuccess { points ->
                if (points.isNotEmpty()) {
                    klineCache[normalized] = CachedKlines(fetchedAtMs = now, points = points)
                }
            }
        }

    private fun fetchBinanceRestSnapshot(symbol: String): MarketTickerSnapshot? {
        val hosts = listOf(PRIMARY_REST_HOST, FALLBACK_REST_HOST)
        for (host in hosts) {
            val request = Request.Builder()
                .url("https://$host/api/v3/ticker/24hr?symbol=$symbol")
                .build()
            val snap = runCatching {
                restClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body.string()
                    parseBinance24hrSnapshot(body, symbol)
                }
            }.getOrNull()
            if (snap != null) return snap
        }
        return null
    }

    private fun parseBinance24hrSnapshot(rawJson: String, fallbackSymbol: String): MarketTickerSnapshot? {
        val obj = json.parseToJsonElement(rawJson).jsonObject
        val sym = obj["symbol"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase() ?: fallbackSymbol
        val last = obj["lastPrice"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return null
        if (last <= 0.0) return null
        val open = obj["openPrice"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: last
        val high = obj["highPrice"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: last
        val low = obj["lowPrice"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: last
        val vol = obj["volume"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0
        val changePct = obj["priceChangePercent"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            ?: if (open > 0.0) ((last - open) / open) * 100.0 else 0.0
        val (base, quote) = BinancePopularSymbols.splitSymbol(sym)
        return MarketTickerSnapshot(
            symbol = sym,
            baseAsset = base,
            quoteAsset = quote,
            lastPrice = last,
            openPrice24h = open,
            highPrice24h = high,
            lowPrice24h = low,
            volume24h = vol,
            changePercent24h = changePct,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    private fun fetchYahooSnapshot(symbol: String): MarketTickerSnapshot? {
        val encoded = URLEncoder.encode(symbol, Charsets.UTF_8.name())
        val hosts = listOf(PRIMARY_YAHOO_HOST, FALLBACK_YAHOO_HOST)
        for (host in hosts) {
            val request = Request.Builder()
                .url("https://$host/v8/finance/chart/$encoded?interval=1d&range=5d")
                .header("User-Agent", YAHOO_USER_AGENT)
                .build()
            val snap = runCatching {
                restClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body.string()
                    parseYahooSnapshot(body, symbol)
                }
            }.getOrNull()
            if (snap != null) return snap
        }
        return null
    }

    private fun parseYahooSnapshot(rawJson: String, symbol: String): MarketTickerSnapshot? {
        val result = firstYahooChartResult(rawJson) ?: return null
        val meta = result["meta"]?.jsonObject ?: return null
        val last = meta["regularMarketPrice"]?.jsonPrimitive?.doubleOrNull ?: return null
        if (last <= 0.0) return null
        val prevClose = meta["regularMarketPreviousClose"]?.jsonPrimitive?.doubleOrNull
            ?: meta["previousClose"]?.jsonPrimitive?.doubleOrNull
            ?: meta["chartPreviousClose"]?.jsonPrimitive?.doubleOrNull
            ?: last
        val high = meta["regularMarketDayHigh"]?.jsonPrimitive?.doubleOrNull ?: last
        val low = meta["regularMarketDayLow"]?.jsonPrimitive?.doubleOrNull ?: last
        val vol = meta["regularMarketVolume"]?.jsonPrimitive?.doubleOrNull ?: 0.0
        val marketTimeSec = meta["regularMarketTime"]?.jsonPrimitive?.longOrNull ?: 0L
        val changePct = if (prevClose > 0.0) ((last - prevClose) / prevClose) * 100.0 else 0.0
        val (base, parsedQuote) = BinancePopularSymbols.splitSymbol(symbol)
        val metaCurrency = meta["currency"]?.jsonPrimitive?.contentOrNull?.uppercase().orEmpty()
        return MarketTickerSnapshot(
            symbol = symbol,
            baseAsset = base,
            quoteAsset = parsedQuote.ifBlank { metaCurrency.ifBlank { "USD" } },
            lastPrice = last,
            openPrice24h = prevClose,
            highPrice24h = high,
            lowPrice24h = low,
            volume24h = vol,
            changePercent24h = changePct,
            updatedAtEpochMs = if (marketTimeSec > 0L) marketTimeSec * 1000L else System.currentTimeMillis(),
        )
    }

    private fun fetchBinanceKlines(symbol: String, limit: Int): Result<List<MarketKlinePoint>> {
        val hosts = listOf(PRIMARY_REST_HOST, FALLBACK_REST_HOST)
        var lastError: Throwable? = null
        for (host in hosts) {
            val request = Request.Builder()
                .url("https://$host/api/v3/klines?symbol=$symbol&interval=1m&limit=$limit")
                .build()
            val attempt = runCatching {
                restClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Binance klines HTTP ${response.code}")
                    }
                    parseKlines(response.body.string())
                }
            }
            val points = attempt.getOrNull()
            if (!points.isNullOrEmpty()) return Result.success(points)
            lastError = attempt.exceptionOrNull()
        }
        return Result.failure(lastError ?: IllegalStateException("Unable to load klines for $symbol"))
    }

    /**
     * Cascades Yahoo Finance chart intervals (`1d/5m` -> `5d/15m` -> `1mo/1h`) so CME futures
     * (`GC=F`, `SI=F`) outside intraday windows still return rich historical candles.
     */
    private fun fetchYahooKlines(symbol: String, limit: Int): Result<List<MarketKlinePoint>> {
        val encoded = URLEncoder.encode(symbol, Charsets.UTF_8.name())
        val hosts = listOf(PRIMARY_YAHOO_HOST, FALLBACK_YAHOO_HOST)
        var lastError: Throwable? = null
        for ((range, interval) in YAHOO_KLINE_WINDOWS) {
            for (host in hosts) {
                val request = Request.Builder()
                    .url("https://$host/v8/finance/chart/$encoded?interval=$interval&range=$range")
                    .header("User-Agent", YAHOO_USER_AGENT)
                    .build()
                val attempt = runCatching {
                    restClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            error("Yahoo klines HTTP ${response.code}")
                        }
                        parseYahooKlines(response.body.string(), limit)
                    }
                }
                val points = attempt.getOrNull()
                if (!points.isNullOrEmpty()) return Result.success(points)
                lastError = attempt.exceptionOrNull()
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Unable to load Yahoo klines for $symbol"))
    }

    private fun firstYahooChartResult(rawJson: String): JsonObject? {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val results = root["chart"]?.jsonObject?.get("result") as? JsonArray ?: return null
        return results.firstOrNull() as? JsonObject
    }

    private fun parseYahooKlines(rawJson: String, limit: Int): List<MarketKlinePoint> {
        val result = firstYahooChartResult(rawJson) ?: return emptyList()
        val timestamps = result["timestamp"] as? JsonArray ?: return emptyList()
        val quoteObj = result["indicators"]?.jsonObject
            ?.get("quote")?.let { it as? JsonArray }
            ?.firstOrNull() as? JsonObject ?: return emptyList()
        val opens = quoteObj["open"] as? JsonArray
        val highs = quoteObj["high"] as? JsonArray
        val lows = quoteObj["low"] as? JsonArray
        val closes = quoteObj["close"] as? JsonArray ?: return emptyList()

        val points = ArrayList<MarketKlinePoint>(timestamps.size)
        val count = minOf(timestamps.size, closes.size)
        for (i in 0 until count) {
            val tsSec = timestamps[i].jsonPrimitive.longOrNull ?: continue
            val close = closes[i].jsonPrimitive.doubleOrNull ?: continue
            val open = opens?.getOrNull(i)?.jsonPrimitive?.doubleOrNull ?: close
            val high = highs?.getOrNull(i)?.jsonPrimitive?.doubleOrNull ?: maxOf(open, close)
            val low = lows?.getOrNull(i)?.jsonPrimitive?.doubleOrNull ?: minOf(open, close)
            points.add(
                MarketKlinePoint(
                    openTimeMs = tsSec * 1000L,
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                ),
            )
        }
        return if (points.size > limit) points.takeLast(limit) else points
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
        const val PRIMARY_YAHOO_HOST = "query1.finance.yahoo.com"
        const val FALLBACK_YAHOO_HOST = "query2.finance.yahoo.com"
        const val YAHOO_USER_AGENT = "Mozilla/5.0"
        const val FLUSH_INTERVAL_MS = 500L
        const val KLINE_CACHE_TTL_MS = 30_000L
        const val YAHOO_POLL_INTERVAL_SECONDS = 30L
        const val OFFLINE_RECHECK_SECONDS = 15L
        val RECONNECT_DELAYS_SEC = listOf(2L, 4L, 8L, 16L, 30L, 60L, 120L)
        val YAHOO_KLINE_WINDOWS = listOf(
            "1d" to "5m",
            "5d" to "15m",
            "1mo" to "1h",
        )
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
