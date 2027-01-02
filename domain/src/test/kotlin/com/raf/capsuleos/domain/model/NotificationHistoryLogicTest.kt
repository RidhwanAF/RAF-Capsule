package com.raf.capsuleos.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationHistoryLogicTest {

    @Test
    fun pruneExpired_dropsOlderThan24HoursKeepsBoundarySortsAndCapsAt500() {
        val nowMs = 100_000_000L
        val cutoff = nowMs - NotificationHistoryLogic.RETENTION_WINDOW_MS
        val stale = entry("stale", "com.a", "App A", "Old", "Body", cutoff - 1L)
        val boundary = entry("boundary", "com.a", "App A", "Boundary", "Body", cutoff)
        val newer = entry("newer", "com.b", "App B", "New", "Body", nowMs - 1_000L)

        val result = NotificationHistoryLogic.pruneExpired(listOf(stale, boundary, newer), nowMs)
        assertEquals(listOf("newer", "boundary"), result.map { it.id })

        val many = (1..520).map { idx ->
            entry("id_$idx", "com.app", "App", "T$idx", "B$idx", nowMs - (520 - idx))
        }
        val capped = NotificationHistoryLogic.pruneExpired(many, nowMs)
        assertEquals(NotificationHistoryLogic.MAX_STORED_ENTRIES, capped.size)
        assertEquals("id_520", capped.first().id)
        assertEquals("id_21", capped.last().id)
    }

    @Test
    fun pruneAndAppend_suppressesDuplicatesWithin5sAllowsLaterIgnoresStaleAndCaps() {
        val nowMs = 100_000_000L
        val base = entry("1", "com.chat", "Chat", "Hi", "Hello", nowMs - 10_000L)

        val dupWithinWindow = entry("2", "com.chat", "Chat", "Hi", "Hello", nowMs - 5_500L)
        val afterDup = NotificationHistoryLogic.pruneAndAppend(listOf(base), dupWithinWindow, nowMs)
        assertEquals(listOf("1"), afterDup.map { it.id })

        val sameAfterWindow = entry("3", "com.chat", "Chat", "Hi", "Hello", nowMs - 4_000L)
        val afterValid = NotificationHistoryLogic.pruneAndAppend(afterDup, sameAfterWindow, nowMs)
        assertEquals(listOf("3", "1"), afterValid.map { it.id })

        val staleIncoming = entry(
            "stale",
            "com.chat",
            "Chat",
            "Stale",
            "Old",
            nowMs - NotificationHistoryLogic.RETENTION_WINDOW_MS - 500L,
        )
        val afterStale = NotificationHistoryLogic.pruneAndAppend(afterValid, staleIncoming, nowMs)
        assertEquals(listOf("3", "1"), afterStale.map { it.id })

        val full = (1..NotificationHistoryLogic.MAX_STORED_ENTRIES).map { idx ->
            entry("e_$idx", "com.app$idx", "App $idx", "T$idx", "B$idx", nowMs - 10_000L + idx)
        }
        val added = NotificationHistoryLogic.pruneAndAppend(
            full,
            entry("latest", "com.new", "New", "Alert", "Ping", nowMs),
            nowMs,
        )
        assertEquals(NotificationHistoryLogic.MAX_STORED_ENTRIES, added.size)
        assertEquals("latest", added.first().id)
    }

    @Test
    fun filterAndGroupByApp_groupsNewestFirstFiltersCaseInsensitivelyAndByPackage() {
        val nowMs = 100_000_000L
        val records = listOf(
            entry("a1", "com.alpha", "Alpha Mail", "Invoice", "Paid in full", nowMs - 20_000L),
            entry("b1", "com.beta", "Beta Chat", "Alice", "See you at lunch", nowMs - 10_000L),
            entry("a2", "com.alpha", "Alpha Mail", "Receipt", "Order shipped", nowMs - 2_000L),
            entry("old", "com.gamma", "Gamma", "Expired", "Gone", nowMs - NotificationHistoryLogic.RETENTION_WINDOW_MS - 1L),
        )

        val allGroups = NotificationHistoryLogic.filterAndGroupByApp(
            entries = records,
            query = "",
            selectedPackage = null,
            nowMs = nowMs,
        )
        assertEquals(listOf("com.alpha", "com.beta"), allGroups.map { it.packageName })
        assertEquals(listOf("a2", "a1"), allGroups[0].entries.map { it.id })
        assertEquals(listOf("b1"), allGroups[1].entries.map { it.id })

        val byQueryText = NotificationHistoryLogic.filterAndGroupByApp(
            entries = records,
            query = "LUNCH",
            selectedPackage = null,
            nowMs = nowMs,
        )
        assertEquals(listOf("com.beta"), byQueryText.map { it.packageName })

        val byQueryPkg = NotificationHistoryLogic.filterAndGroupByApp(
            entries = records,
            query = "com.alpha",
            selectedPackage = null,
            nowMs = nowMs,
        )
        assertEquals(listOf("com.alpha"), byQueryPkg.map { it.packageName })
        assertEquals(2, byQueryPkg.first().entries.size)

        val bySelectedPkg = NotificationHistoryLogic.filterAndGroupByApp(
            entries = records,
            query = "paid",
            selectedPackage = "com.beta",
            nowMs = nowMs,
        )
        assertTrue(bySelectedPkg.isEmpty())
    }

    private fun entry(
        id: String,
        pkg: String,
        appName: String,
        title: String,
        text: String,
        timestampMs: Long,
    ) = NotificationHistoryEntry(
        id = id,
        packageName = pkg,
        appName = appName,
        title = title,
        text = text,
        timestampMs = timestampMs,
    )
}
