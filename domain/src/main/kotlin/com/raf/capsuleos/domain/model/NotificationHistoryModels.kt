package com.raf.capsuleos.domain.model

import kotlin.math.abs

/**
 * Single persisted notification history record kept locally for up to 24 hours.
 *
 * @property id Stable unique identifier for deletion and LazyColumn keys.
 * @property packageName Originating Android package name.
 * @property appName Human-readable application name.
 * @property title Notification headline.
 * @property text Notification message body preview.
 * @property timestampMs Post epoch timestamp in milliseconds.
 */
data class NotificationHistoryEntry(
    val id: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long,
)

/**
 * Notifications grouped under their originating application, sorted newest-first.
 */
data class NotificationHistoryAppGroup(
    val packageName: String,
    val appName: String,
    val latestTimestampMs: Long,
    val entries: List<NotificationHistoryEntry>,
)

/**
 * Pure domain retention, deduplication, search, and grouping logic for 24-hour Notification History.
 */
object NotificationHistoryLogic {
    const val RETENTION_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val MAX_STORED_ENTRIES = 500
    const val DEDUP_WINDOW_MS = 5_000L

    /** Removes entries older than 24 hours relative to [nowMs]. */
    fun pruneExpired(
        entries: List<NotificationHistoryEntry>,
        nowMs: Long,
    ): List<NotificationHistoryEntry> {
        val cutoff = nowMs - RETENTION_WINDOW_MS
        return entries
            .filter { it.timestampMs >= cutoff }
            .sortedByDescending { it.timestampMs }
            .take(MAX_STORED_ENTRIES)
    }

    /**
     * Prunes entries older than 24 hours, suppresses exact duplicates posted by the same app
     * within [DEDUP_WINDOW_MS], prepends [incoming], and caps total size to [MAX_STORED_ENTRIES].
     */
    fun pruneAndAppend(
        existing: List<NotificationHistoryEntry>,
        incoming: NotificationHistoryEntry,
        nowMs: Long,
    ): List<NotificationHistoryEntry> {
        val cutoff = nowMs - RETENTION_WINDOW_MS
        val freshExisting = existing.filter { it.timestampMs >= cutoff }
        if (incoming.timestampMs < cutoff) {
            return freshExisting.sortedByDescending { it.timestampMs }.take(MAX_STORED_ENTRIES)
        }
        val isDuplicate = freshExisting.any { candidate ->
            candidate.packageName == incoming.packageName &&
                candidate.title == incoming.title &&
                candidate.text == incoming.text &&
                abs(incoming.timestampMs - candidate.timestampMs) <= DEDUP_WINDOW_MS
        }
        if (isDuplicate) {
            return freshExisting.sortedByDescending { it.timestampMs }.take(MAX_STORED_ENTRIES)
        }
        return (listOf(incoming) + freshExisting)
            .sortedByDescending { it.timestampMs }
            .take(MAX_STORED_ENTRIES)
    }

    /**
     * Prunes expired entries, filters by case-insensitive [query] (matching app name, title, body,
     * or package name) and optional [selectedPackage], and groups records by app newest-first.
     */
    fun filterAndGroupByApp(
        entries: List<NotificationHistoryEntry>,
        query: String,
        selectedPackage: String?,
        nowMs: Long,
    ): List<NotificationHistoryAppGroup> {
        val normalizedQuery = query.trim().lowercase()
        val fresh = pruneExpired(entries, nowMs)
        val filtered = fresh.filter { entry ->
            val pkgMatches = selectedPackage.isNullOrBlank() || entry.packageName == selectedPackage
            val queryMatches = normalizedQuery.isEmpty() ||
                entry.appName.lowercase().contains(normalizedQuery) ||
                entry.title.lowercase().contains(normalizedQuery) ||
                entry.text.lowercase().contains(normalizedQuery) ||
                entry.packageName.lowercase().contains(normalizedQuery)
            pkgMatches && queryMatches
        }
        return filtered
            .groupBy { it.packageName }
            .map { (pkg, items) ->
                val sorted = items.sortedByDescending { it.timestampMs }
                val latest = sorted.first()
                NotificationHistoryAppGroup(
                    packageName = pkg,
                    appName = latest.appName.ifBlank { pkg },
                    latestTimestampMs = latest.timestampMs,
                    entries = sorted,
                )
            }
            .sortedByDescending { it.latestTimestampMs }
    }
}
