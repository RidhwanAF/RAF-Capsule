package com.raf.capsuleos.domain.model

/**
 * Real-time spot ticker snapshot streamed from Binance's public WebSocket miniTicker feed.
 *
 * @property symbol Uppercase Binance spot trading pair (e.g., `BTCUSDT`).
 * @property baseAsset Base currency symbol (e.g., `BTC`).
 * @property quoteAsset Quote currency symbol (e.g., `USDT`).
 * @property lastPrice Latest traded price.
 * @property openPrice24h Rolling 24-hour open price.
 * @property highPrice24h Rolling 24-hour high price.
 * @property lowPrice24h Rolling 24-hour low price.
 * @property volume24h Rolling 24-hour base asset volume.
 * @property changePercent24h Rolling 24-hour percentage change computed from `(last - open) / open * 100`.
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
 * Single candlestick / kline data point returned by Binance's public `/api/v3/klines` endpoint.
 */
data class MarketKlinePoint(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
)

/**
 * Curated spot pair entry displayed in the Live Market Ticker customization screen.
 */
data class MarketCatalogEntry(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
    val displayName: String,
)

/**
 * Curated catalog of popular Binance spot markets requiring no API key or account.
 */
object BinancePopularSymbols {
    const val MAX_SELECTED_SYMBOLS = 5
    private val KNOWN_QUOTES = listOf("USDT", "FDUSD", "USDC", "BTC", "ETH", "BNB")

    val entries: List<MarketCatalogEntry> = listOf(
        MarketCatalogEntry("BTCUSDT", "BTC", "USDT", "Bitcoin"),
        MarketCatalogEntry("ETHUSDT", "ETH", "USDT", "Ethereum"),
        MarketCatalogEntry("SOLUSDT", "SOL", "USDT", "Solana"),
        MarketCatalogEntry("BNBUSDT", "BNB", "USDT", "BNB"),
        MarketCatalogEntry("XRPUSDT", "XRP", "USDT", "XRP"),
        MarketCatalogEntry("ADAUSDT", "ADA", "USDT", "Cardano"),
        MarketCatalogEntry("DOGEUSDT", "DOGE", "USDT", "Dogecoin"),
        MarketCatalogEntry("AVAXUSDT", "AVAX", "USDT", "Avalanche"),
        MarketCatalogEntry("LINKUSDT", "LINK", "USDT", "Chainlink"),
        MarketCatalogEntry("TONUSDT", "TON", "USDT", "Toncoin"),
        MarketCatalogEntry("SUIUSDT", "SUI", "USDT", "Sui"),
        MarketCatalogEntry("DOTUSDT", "DOT", "USDT", "Polkadot"),
        MarketCatalogEntry("LTCUSDT", "LTC", "USDT", "Litecoin"),
        MarketCatalogEntry("BCHUSDT", "BCH", "USDT", "Bitcoin Cash"),
        MarketCatalogEntry("TRXUSDT", "TRX", "USDT", "TRON"),
        MarketCatalogEntry("NEARUSDT", "NEAR", "USDT", "NEAR Protocol"),
        MarketCatalogEntry("APTUSDT", "APT", "USDT", "Aptos"),
        MarketCatalogEntry("ARBUSDT", "ARB", "USDT", "Arbitrum"),
        MarketCatalogEntry("OPUSDT", "OP", "USDT", "Optimism"),
        MarketCatalogEntry("UNIUSDT", "UNI", "USDT", "Uniswap"),
        MarketCatalogEntry("AAVEUSDT", "AAVE", "USDT", "Aave"),
        MarketCatalogEntry("PEPEUSDT", "PEPE", "USDT", "Pepe"),
        MarketCatalogEntry("SHIBUSDT", "SHIB", "USDT", "Shiba Inu"),
        MarketCatalogEntry("ATOMUSDT", "ATOM", "USDT", "Cosmos"),
        MarketCatalogEntry("HBARUSDT", "HBAR", "USDT", "Hedera"),
        MarketCatalogEntry("XLMUSDT", "XLM", "USDT", "Stellar"),
        MarketCatalogEntry("FILUSDT", "FIL", "USDT", "Filecoin"),
        MarketCatalogEntry("ICPUSDT", "ICP", "USDT", "Internet Computer"),
        MarketCatalogEntry("VETUSDT", "VET", "USDT", "VeChain"),
        MarketCatalogEntry("RENDERUSDT", "RENDER", "USDT", "Render"),
        MarketCatalogEntry("FETUSDT", "FET", "USDT", "Artificial Superintelligence"),
        MarketCatalogEntry("INJUSDT", "INJ", "USDT", "Injective"),
        MarketCatalogEntry("WIFUSDT", "WIF", "USDT", "dogwifhat"),
        MarketCatalogEntry("BONKUSDT", "BONK", "USDT", "Bonk"),
        MarketCatalogEntry("ETCUSDT", "ETC", "USDT", "Ethereum Classic"),
        MarketCatalogEntry("ALGOUSDT", "ALGO", "USDT", "Algorand"),
        MarketCatalogEntry("SEIUSDT", "SEI", "USDT", "Sei"),
        MarketCatalogEntry("TIAUSDT", "TIA", "USDT", "Celestia"),
        MarketCatalogEntry("JUPUSDT", "JUP", "USDT", "Jupiter"),
        MarketCatalogEntry("STXUSDT", "STX", "USDT", "Stacks"),
        MarketCatalogEntry("GRTUSDT", "GRT", "USDT", "The Graph"),
        MarketCatalogEntry("RUNEUSDT", "RUNE", "USDT", "THORChain"),
        MarketCatalogEntry("LDOUSDT", "LDO", "USDT", "Lido DAO"),
        MarketCatalogEntry("MKRUSDT", "MKR", "USDT", "Maker"),
        MarketCatalogEntry("TAOUSDT", "TAO", "USDT", "Bittensor"),
        MarketCatalogEntry("ENAUSDT", "ENA", "USDT", "Ethena"),
        MarketCatalogEntry("ONDOUSDT", "ONDO", "USDT", "Ondo"),
        MarketCatalogEntry("PAXGUSDT", "PAXG", "USDT", "PAX Gold"),
        MarketCatalogEntry("FDUSDUSDT", "FDUSD", "USDT", "First Digital USD"),
        MarketCatalogEntry("ETHBTC", "ETH", "BTC", "Ethereum / Bitcoin"),
        MarketCatalogEntry("SOLBTC", "SOL", "BTC", "Solana / Bitcoin"),
        MarketCatalogEntry("SOLETH", "SOL", "ETH", "Solana / Ethereum"),
    )

    /** Splits an uppercase Binance spot symbol into `(baseAsset, quoteAsset)`. */
    fun splitSymbol(rawSymbol: String): Pair<String, String> {
        val sym = rawSymbol.trim().uppercase()
        for (quote in KNOWN_QUOTES) {
            if (sym.length > quote.length && sym.endsWith(quote)) {
                return sym.removeSuffix(quote) to quote
            }
        }
        return sym to ""
    }

    /** Returns true when [rawSymbol] matches a valid Binance uppercase alphanumeric pair format. */
    fun isValidSymbol(rawSymbol: String): Boolean {
        val sym = rawSymbol.trim().uppercase()
        return sym.length in 4..16 && sym.all { it in 'A'..'Z' || it in '0'..'9' }
    }
}
