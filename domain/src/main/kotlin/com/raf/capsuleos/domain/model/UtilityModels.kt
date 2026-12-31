package com.raf.capsuleos.domain.model

/**
 * User-selected launcher shortcut item rendered in the swipeable App Shortcuts capsule card.
 *
 * @property packageName Target Android application package identifier.
 * @property label Human-readable launcher label.
 * @property iconBytes Optional compressed PNG icon bytes for rendering inside the overlay.
 */
data class AppShortcutItem(
    val packageName: String,
    val label: String,
    val iconBytes: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AppShortcutItem) return false
        return packageName == other.packageName &&
            label == other.label &&
            iconBytes.contentEquals(other.iconBytes)
    }

    override fun hashCode(): Int {
        var result = packageName.hashCode()
        result = 31 * result + label.hashCode()
        result = 31 * result + (iconBytes?.contentHashCode() ?: 0)
        return result
    }
}

/**
 * Media sleep timer countdown state hosted by the coordinator.
 */
data class SleepTimerState(
    val isActive: Boolean = false,
    val endsAtEpochMs: Long = 0L,
    val totalDurationMinutes: Int = 0,
) {
    /** Returns remaining milliseconds against [nowMs], clamped at `0L`. */
    fun remainingMs(nowMs: Long): Long = if (isActive) {
        (endsAtEpochMs - nowMs).coerceAtLeast(0L)
    } else {
        0L
    }
}

/**
 * Mini stopwatch state accessible from Quick Hub and mirrored as a chronometer Live Activity.
 */
data class StopwatchState(
    val isRunning: Boolean = false,
    val accumulatedMs: Long = 0L,
    val startedAtEpochMs: Long = 0L,
) {
    /** Computes live elapsed milliseconds at [nowEpochMs]. */
    fun elapsedMs(nowEpochMs: Long): Long = if (isRunning) {
        accumulatedMs + (nowEpochMs - startedAtEpochMs).coerceAtLeast(0L)
    } else {
        accumulatedMs
    }
}
