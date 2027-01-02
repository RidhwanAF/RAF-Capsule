package com.raf.capsuleos.domain.model

/**
 * Market asset class displayed as filter categories in the customization screen.
 */
enum class MarketCategory {
    METALS,
    CRYPTO,
    US_STOCKS,
    INDICES_FX,
}

/**
 * Free keyless public data source backing a market symbol.
 */
enum class MarketDataProvider {
    BINANCE,
    YAHOO,
}

/**
 * Controls whether the Live Market Ticker stays persistently in the horizontal capsule carousel
 * (`ALWAYS`, default) or only pops into horizontal expand periodically to conserve battery.
 */
enum class MarketHorizontalDisplayMode(val intervalMs: Long) {
    ALWAYS(0L),
    EVERY_10_SECONDS(10_000L),
    EVERY_15_SECONDS(15_000L),
    EVERY_30_SECONDS(30_000L),
    EVERY_1_MINUTE(60_000L),
}

/**
 * Result of verifying a custom symbol against live Binance/Yahoo public endpoints
 * before adding it to the user's watchlist.
 */
sealed interface MarketSymbolValidationResult {
    data class Valid(
        val entry: MarketCatalogEntry,
        val snapshot: MarketTickerSnapshot,
    ) : MarketSymbolValidationResult

    data class Unavailable(
        val rawQuery: String,
        val reason: String,
    ) : MarketSymbolValidationResult
}

/**
 * Real-time spot or futures/equity ticker snapshot from public keyless feeds.
 *
 * @property symbol Uppercase market symbol (e.g., `BTCUSDT`, `GC=F`, `AAPL`, `^GSPC`).
 * @property baseAsset Base currency or instrument code (e.g., `BTC`, `GC=F`, `AAPL`).
 * @property quoteAsset Quote currency symbol (e.g., `USDT`, `USD`).
 * @property lastPrice Latest traded price.
 * @property openPrice24h Rolling 24-hour or previous close reference price.
 * @property highPrice24h Session / 24-hour high price.
 * @property lowPrice24h Session / 24-hour low price.
 * @property volume24h Rolling 24-hour or session volume.
 * @property changePercent24h Percentage change computed from `(last - open) / open * 100`.
 * @property updatedAtEpochMs Epoch timestamp in milliseconds when the snapshot was received.
 */
data class MarketTickerSnapshot(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
    val lastPrice: Double,
    val openPrice24h: Double,
    val highPrice24h: Double,
    val lowPrice24h: Double,
    val volume24h: Double,
    val changePercent24h: Double,
    val updatedAtEpochMs: Long,
)

/**
 * Single candlestick / kline data point returned by Binance or Yahoo public chart endpoints.
 */
data class MarketKlinePoint(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
)

/**
 * Curated market entry displayed in the Live Market Ticker customization screen.
 */
data class MarketCatalogEntry(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
    val displayName: String,
    val category: MarketCategory = MarketCategory.CRYPTO,
    val provider: MarketDataProvider = MarketDataProvider.BINANCE,
    val shortLabel: String = baseAsset,
)

/**
 * Curated catalog of popular public Metals, Crypto, US Stocks, Indices & FX symbols
 * requiring zero API keys or user accounts.
 */
object BinancePopularSymbols {
    const val MAX_SELECTED_SYMBOLS = 10
    val DEFAULT_SELECTED_SYMBOLS: List<String> = listOf("GC=F", "SI=F", "BTCUSDT", "ETHUSDT")
    private val KNOWN_QUOTES = listOf("USDT", "FDUSD", "USDC", "BTC", "ETH", "BNB")

    private val ALIASES: Map<String, String> = mapOf(
        "GOLD" to "GC=F",
        "XAU" to "GC=F",
        "XAUUSD" to "GC=F",
        "XAU/USD" to "GC=F",
        "SILVER" to "SI=F",
        "XAG" to "SI=F",
        "XAGUSD" to "SI=F",
        "XAG/USD" to "SI=F",
        "PLATINUM" to "PL=F",
        "XPT" to "PL=F",
        "XPTUSD" to "PL=F",
        "PALLADIUM" to "PA=F",
        "XPD" to "PA=F",
        "XPDUSD" to "PA=F",
        "COPPER" to "HG=F",
        "SPX" to "^GSPC",
        "SP500" to "^GSPC",
        "S&P500" to "^GSPC",
        "NASDAQ" to "^IXIC",
        "NDX" to "^IXIC",
        "DOW" to "^DJI",
        "DJI" to "^DJI",
        "EURUSD" to "EURUSD=X",
        "EUR/USD" to "EURUSD=X",
        "USDJPY" to "USDJPY=X",
        "USD/JPY" to "USDJPY=X",
        "USDIDR" to "USDIDR=X",
        "USD/IDR" to "USDIDR=X",
    )

    val entries: List<MarketCatalogEntry> = listOf(
        // Metals & Commodities
        MarketCatalogEntry("GC=F", "GC=F", "USD", "Gold Futures", MarketCategory.METALS, MarketDataProvider.YAHOO, "GOLD"),
        MarketCatalogEntry("SI=F", "SI=F", "USD", "Silver Futures", MarketCategory.METALS, MarketDataProvider.YAHOO, "SILVER"),
        MarketCatalogEntry("PAXGUSDT", "PAXG", "USDT", "PAX Gold (Spot)", MarketCategory.METALS, MarketDataProvider.BINANCE, "PAXG"),
        MarketCatalogEntry("PL=F", "PL=F", "USD", "Platinum Futures", MarketCategory.METALS, MarketDataProvider.YAHOO, "PLAT"),
        MarketCatalogEntry("PA=F", "PA=F", "USD", "Palladium Futures", MarketCategory.METALS, MarketDataProvider.YAHOO, "PALL"),
        MarketCatalogEntry("HG=F", "HG=F", "USD", "Copper Futures", MarketCategory.METALS, MarketDataProvider.YAHOO, "COPPER"),

        // Crypto (Binance Spot)
        MarketCatalogEntry("BTCUSDT", "BTC", "USDT", "Bitcoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "BTC"),
        MarketCatalogEntry("ETHUSDT", "ETH", "USDT", "Ethereum", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ETH"),
        MarketCatalogEntry("SOLUSDT", "SOL", "USDT", "Solana", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "SOL"),
        MarketCatalogEntry("BNBUSDT", "BNB", "USDT", "BNB", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "BNB"),
        MarketCatalogEntry("XRPUSDT", "XRP", "USDT", "XRP", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "XRP"),
        MarketCatalogEntry("ADAUSDT", "ADA", "USDT", "Cardano", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ADA"),
        MarketCatalogEntry("DOGEUSDT", "DOGE", "USDT", "Dogecoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "DOGE"),
        MarketCatalogEntry("AVAXUSDT", "AVAX", "USDT", "Avalanche", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "AVAX"),
        MarketCatalogEntry("LINKUSDT", "LINK", "USDT", "Chainlink", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "LINK"),
        MarketCatalogEntry("TONUSDT", "TON", "USDT", "Toncoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "TON"),
        MarketCatalogEntry("SUIUSDT", "SUI", "USDT", "Sui", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "SUI"),
        MarketCatalogEntry("DOTUSDT", "DOT", "USDT", "Polkadot", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "DOT"),
        MarketCatalogEntry("LTCUSDT", "LTC", "USDT", "Litecoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "LTC"),
        MarketCatalogEntry("BCHUSDT", "BCH", "USDT", "Bitcoin Cash", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "BCH"),
        MarketCatalogEntry("TRXUSDT", "TRX", "USDT", "TRON", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "TRX"),
        MarketCatalogEntry("NEARUSDT", "NEAR", "USDT", "NEAR Protocol", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "NEAR"),
        MarketCatalogEntry("APTUSDT", "APT", "USDT", "Aptos", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "APT"),
        MarketCatalogEntry("ARBUSDT", "ARB", "USDT", "Arbitrum", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ARB"),
        MarketCatalogEntry("OPUSDT", "OP", "USDT", "Optimism", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "OP"),
        MarketCatalogEntry("UNIUSDT", "UNI", "USDT", "Uniswap", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "UNI"),
        MarketCatalogEntry("AAVEUSDT", "AAVE", "USDT", "Aave", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "AAVE"),
        MarketCatalogEntry("PEPEUSDT", "PEPE", "USDT", "Pepe", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "PEPE"),
        MarketCatalogEntry("SHIBUSDT", "SHIB", "USDT", "Shiba Inu", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "SHIB"),
        MarketCatalogEntry("ATOMUSDT", "ATOM", "USDT", "Cosmos", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ATOM"),
        MarketCatalogEntry("HBARUSDT", "HBAR", "USDT", "Hedera", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "HBAR"),
        MarketCatalogEntry("XLMUSDT", "XLM", "USDT", "Stellar", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "XLM"),
        MarketCatalogEntry("FILUSDT", "FIL", "USDT", "Filecoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "FIL"),
        MarketCatalogEntry("ICPUSDT", "ICP", "USDT", "Internet Computer", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ICP"),
        MarketCatalogEntry("RENDERUSDT", "RENDER", "USDT", "Render", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "RENDER"),
        MarketCatalogEntry("FETUSDT", "FET", "USDT", "Artificial Superintelligence", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "FET"),
        MarketCatalogEntry("INJUSDT", "INJ", "USDT", "Injective", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "INJ"),
        MarketCatalogEntry("WIFUSDT", "WIF", "USDT", "dogwifhat", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "WIF"),
        MarketCatalogEntry("BONKUSDT", "BONK", "USDT", "Bonk", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "BONK"),
        MarketCatalogEntry("ETCUSDT", "ETC", "USDT", "Ethereum Classic", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ETC"),
        MarketCatalogEntry("ALGOUSDT", "ALGO", "USDT", "Algorand", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ALGO"),
        MarketCatalogEntry("SEIUSDT", "SEI", "USDT", "Sei", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "SEI"),
        MarketCatalogEntry("TIAUSDT", "TIA", "USDT", "Celestia", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "TIA"),
        MarketCatalogEntry("JUPUSDT", "JUP", "USDT", "Jupiter", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "JUP"),
        MarketCatalogEntry("STXUSDT", "STX", "USDT", "Stacks", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "STX"),
        MarketCatalogEntry("GRTUSDT", "GRT", "USDT", "The Graph", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "GRT"),
        MarketCatalogEntry("RUNEUSDT", "RUNE", "USDT", "THORChain", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "RUNE"),
        MarketCatalogEntry("LDOUSDT", "LDO", "USDT", "Lido DAO", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "LDO"),
        MarketCatalogEntry("MKRUSDT", "MKR", "USDT", "Maker", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "MKR"),
        MarketCatalogEntry("TAOUSDT", "TAO", "USDT", "Bittensor", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "TAO"),
        MarketCatalogEntry("ENAUSDT", "ENA", "USDT", "Ethena", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ENA"),
        MarketCatalogEntry("ONDOUSDT", "ONDO", "USDT", "Ondo", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ONDO"),
        MarketCatalogEntry("FDUSDUSDT", "FDUSD", "USDT", "First Digital USD", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "FDUSD"),
        MarketCatalogEntry("ETHBTC", "ETH", "BTC", "Ethereum / Bitcoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "ETH/BTC"),
        MarketCatalogEntry("SOLBTC", "SOL", "BTC", "Solana / Bitcoin", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "SOL/BTC"),
        MarketCatalogEntry("SOLETH", "SOL", "ETH", "Solana / Ethereum", MarketCategory.CRYPTO, MarketDataProvider.BINANCE, "SOL/ETH"),

        // US Stocks & ETFs
        MarketCatalogEntry("AAPL", "AAPL", "USD", "Apple Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "AAPL"),
        MarketCatalogEntry("NVDA", "NVDA", "USD", "NVIDIA Corp.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "NVDA"),
        MarketCatalogEntry("MSFT", "MSFT", "USD", "Microsoft Corp.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "MSFT"),
        MarketCatalogEntry("GOOGL", "GOOGL", "USD", "Alphabet Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "GOOGL"),
        MarketCatalogEntry("AMZN", "AMZN", "USD", "Amazon.com Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "AMZN"),
        MarketCatalogEntry("META", "META", "USD", "Meta Platforms", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "META"),
        MarketCatalogEntry("TSLA", "TSLA", "USD", "Tesla Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "TSLA"),
        MarketCatalogEntry("AMD", "AMD", "USD", "AMD Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "AMD"),
        MarketCatalogEntry("NFLX", "NFLX", "USD", "Netflix Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "NFLX"),
        MarketCatalogEntry("INTC", "INTC", "USD", "Intel Corp.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "INTC"),
        MarketCatalogEntry("PLTR", "PLTR", "USD", "Palantir Tech", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "PLTR"),
        MarketCatalogEntry("COIN", "COIN", "USD", "Coinbase Global", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "COIN"),
        MarketCatalogEntry("MSTR", "MSTR", "USD", "Strategy Inc.", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "MSTR"),
        MarketCatalogEntry("SPY", "SPY", "USD", "SPDR S&P 500 ETF", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "SPY"),
        MarketCatalogEntry("QQQ", "QQQ", "USD", "Invesco QQQ ETF", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "QQQ"),
        MarketCatalogEntry("GLD", "GLD", "USD", "SPDR Gold Shares", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "GLD"),
        MarketCatalogEntry("SLV", "SLV", "USD", "iShares Silver Trust", MarketCategory.US_STOCKS, MarketDataProvider.YAHOO, "SLV"),

        // Indices & FX
        MarketCatalogEntry("^GSPC", "^GSPC", "USD", "S&P 500 Index", MarketCategory.INDICES_FX, MarketDataProvider.YAHOO, "SPX"),
        MarketCatalogEntry("^IXIC", "^IXIC", "USD", "NASDAQ Composite", MarketCategory.INDICES_FX, MarketDataProvider.YAHOO, "NDX"),
        MarketCatalogEntry("^DJI", "^DJI", "USD", "Dow Jones Industrial", MarketCategory.INDICES_FX, MarketDataProvider.YAHOO, "DJI"),
        MarketCatalogEntry("EURUSD=X", "EUR", "USD", "Euro / US Dollar", MarketCategory.INDICES_FX, MarketDataProvider.YAHOO, "EUR/USD"),
        MarketCatalogEntry("USDJPY=X", "USD", "JPY", "US Dollar / Yen", MarketCategory.INDICES_FX, MarketDataProvider.YAHOO, "USD/JPY"),
        MarketCatalogEntry("USDIDR=X", "USD", "IDR", "US Dollar / Rupiah", MarketCategory.INDICES_FX, MarketDataProvider.YAHOO, "USD/IDR"),
    )

    private val entriesBySymbol: Map<String, MarketCatalogEntry> =
        entries.associateBy { it.symbol.uppercase() }

    /** Looks up a curated catalog entry by canonical uppercase symbol or alias. */
    fun findEntry(rawSymbol: String): MarketCatalogEntry? =
        entriesBySymbol[resolveAlias(rawSymbol)]

    /** Resolves user-friendly aliases (e.g. `GOLD`, `XAUUSD`, `SILVER`, `SPX`) to canonical tickers. */
    fun resolveAlias(rawSymbol: String): String {
        val cleaned = rawSymbol.trim().uppercase()
        return ALIASES[cleaned] ?: cleaned
    }

    /** Resolves the public data provider backing [rawSymbol]. */
    fun resolveProvider(rawSymbol: String): MarketDataProvider {
        val sym = resolveAlias(rawSymbol)
        entriesBySymbol[sym]?.let { return it.provider }
        if (sym.startsWith("^") || sym.contains("=") || sym.contains(".") || sym.contains("-")) {
            return MarketDataProvider.YAHOO
        }
        for (quote in KNOWN_QUOTES) {
            if (sym.length > quote.length && sym.endsWith(quote)) {
                return MarketDataProvider.BINANCE
            }
        }
        return MarketDataProvider.YAHOO
    }

    /** Returns a compact pill/chip label (e.g., `GOLD` for `GC=F`, `BTC` for `BTCUSDT`, `SPX` for `^GSPC`). */
    fun displayShortLabel(rawSymbol: String): String {
        val sym = resolveAlias(rawSymbol)
        return entriesBySymbol[sym]?.shortLabel ?: splitSymbol(sym).first
    }

    /** Splits a canonical market symbol into `(baseAsset, quoteAsset)`. */
    fun splitSymbol(rawSymbol: String): Pair<String, String> {
        val sym = resolveAlias(rawSymbol)
        entriesBySymbol[sym]?.let { return it.baseAsset to it.quoteAsset }
        if (sym.endsWith("=X") && sym.length == 8) {
            return sym.substring(0, 3) to sym.substring(3, 6)
        }
        if (sym.endsWith("=F") && sym.length > 2) {
            return sym to "USD"
        }
        for (quote in KNOWN_QUOTES) {
            if (sym.length > quote.length && sym.endsWith(quote)) {
                return sym.removeSuffix(quote) to quote
            }
        }
        return sym to ""
    }

    /**
     * Returns true when [rawSymbol] matches a valid Binance spot pair, US stock ticker,
     * Yahoo futures (`GC=F`), FX (`EURUSD=X`), or index (`^GSPC`) format.
     */
    fun isValidSymbol(rawSymbol: String): Boolean {
        val sym = resolveAlias(rawSymbol)
        return sym.length in 1..18 && sym.all { it in 'A'..'Z' || it in '0'..'9' || it in "=^.-" }
    }
}
