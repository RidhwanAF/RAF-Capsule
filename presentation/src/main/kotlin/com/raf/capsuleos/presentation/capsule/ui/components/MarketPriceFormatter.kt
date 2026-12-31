package com.raf.capsuleos.presentation.capsule.ui.components

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Shared formatting helpers for compact pill prices, full chart headers, deltas, and kline times. */
internal object MarketPriceFormatter {

    fun formatCompactPrice(price: Double): String {
        if (price <= 0.0 || price.isNaN()) return "—"
        return when {
            price >= 100_000.0 -> "${"%.1f".format(Locale.US, price / 1000.0)}K"
            price >= 10_000.0 -> "${"%.2f".format(Locale.US, price / 1000.0)}K"
            price >= 1_000.0 -> DecimalFormat("#,##0").format(price)
            price >= 10.0 -> "%.2f".format(Locale.US, price)
            price >= 1.0 -> "%.3f".format(Locale.US, price)
            price >= 0.01 -> "%.4f".format(Locale.US, price)
            price >= 0.0001 -> "%.6f".format(Locale.US, price)
            else -> "%.8f".format(Locale.US, price)
        }
    }

    fun formatFullPrice(price: Double, quoteAsset: String = "USDT"): String {
        if (price <= 0.0 || price.isNaN()) return "—"
        val prefix = if (quoteAsset.equals("USDT", ignoreCase = true) ||
            quoteAsset.equals("USDC", ignoreCase = true) ||
            quoteAsset.equals("FDUSD", ignoreCase = true)
        ) {
            "$"
        } else {
            ""
        }
        val body = when {
            price >= 1_000.0 -> DecimalFormat("#,##0.00").format(price)
            price >= 1.0 -> DecimalFormat("0.000").format(price)
            price >= 0.01 -> "%.4f".format(Locale.US, price)
            price >= 0.0001 -> "%.6f".format(Locale.US, price)
            else -> "%.8f".format(Locale.US, price)
        }
        val suffix = if (prefix.isEmpty() && quoteAsset.isNotBlank()) " $quoteAsset" else ""
        return "$prefix$body$suffix"
    }

    fun formatPercent(pct: Double): String {
        val sign = if (pct > 0.0001) "+" else ""
        return "$sign${"%.2f".format(Locale.US, pct)}%"
    }

    fun formatDeltaPrice(delta: Double, quoteAsset: String = "USDT"): String {
        val sign = when {
            delta > 0 -> "+"
            delta < 0 -> "-"
            else -> ""
        }
        return "$sign${formatFullPrice(abs(delta), quoteAsset)}"
    }

    fun formatTime(epochMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))

    fun formatDurationMinutes(deltaMs: Long): String {
        val totalMinutes = (abs(deltaMs) / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"
    }
}
