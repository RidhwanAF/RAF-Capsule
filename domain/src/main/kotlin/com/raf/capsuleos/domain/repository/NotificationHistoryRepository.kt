package com.raf.capsuleos.domain.repository

import com.raf.capsuleos.domain.model.NotificationHistoryEntry
import kotlinx.coroutines.flow.Flow

/**
 * Persisted local 24-hour notification history store.
 */
interface NotificationHistoryRepository {
    /** Emits non-expired history entries sorted newest-first. */
    fun observeHistory(): Flow<List<NotificationHistoryEntry>>

    /** Records an incoming notification after pruning expired rows and deduplicating bursts. */
    suspend fun recordNotification(entry: NotificationHistoryEntry)

    /** Deletes any entries older than 24 hours relative to [nowMs]. */
    suspend fun pruneExpired(nowMs: Long = System.currentTimeMillis())

    /** Deletes a single history record by [id]. */
    suspend fun deleteEntry(id: String)

    /** Deletes all stored history entries originating from [packageName]. */
    suspend fun clearAppHistory(packageName: String)

    /** Clears every stored notification history record. */
    suspend fun clearAll()
}
