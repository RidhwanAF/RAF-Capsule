package com.raf.capsuleos.data.notification

import android.content.Context
import com.raf.capsuleos.domain.model.NotificationHistoryEntry
import com.raf.capsuleos.domain.model.NotificationHistoryLogic
import com.raf.capsuleos.domain.repository.NotificationHistoryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Atomic JSON-file-backed implementation of [NotificationHistoryRepository] retaining entries
 * for up to 24 hours on app-private internal storage (zero extra permissions).
 */
@Singleton
class NotificationHistoryRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
) : NotificationHistoryRepository {

    private val ioDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val historyFile = File(appContext.filesDir, HISTORY_FILE_NAME)
    private val _history = MutableStateFlow<List<NotificationHistoryEntry>>(emptyList())

    init {
        scope.launch {
            mutex.withLock {
                val loaded = loadFromDisk()
                val fresh = NotificationHistoryLogic.pruneExpired(loaded, System.currentTimeMillis())
                _history.value = fresh
                if (fresh.size != loaded.size) {
                    writeToDisk(fresh)
                }
            }
        }
    }

    override fun observeHistory(): Flow<List<NotificationHistoryEntry>> = _history.asStateFlow()

    override suspend fun recordNotification(entry: NotificationHistoryEntry) = withContext(ioDispatcher) {
        mutex.withLock {
            val base = if (_history.value.isEmpty() && historyFile.exists()) loadFromDisk() else _history.value
            val updated = NotificationHistoryLogic.pruneAndAppend(
                existing = base,
                incoming = entry,
                nowMs = System.currentTimeMillis(),
            )
            if (updated != _history.value) {
                _history.value = updated
                writeToDisk(updated)
            }
        }
    }

    override suspend fun pruneExpired(nowMs: Long) = withContext(ioDispatcher) {
        mutex.withLock {
            val base = if (_history.value.isEmpty() && historyFile.exists()) loadFromDisk() else _history.value
            val fresh = NotificationHistoryLogic.pruneExpired(base, nowMs)
            if (fresh != _history.value || fresh.size != base.size) {
                _history.value = fresh
                writeToDisk(fresh)
            }
        }
    }

    override suspend fun deleteEntry(id: String) = withContext(ioDispatcher) {
        mutex.withLock {
            val updated = _history.value.filterNot { it.id == id }
            _history.value = updated
            writeToDisk(updated)
        }
    }

    override suspend fun clearAppHistory(packageName: String) = withContext(ioDispatcher) {
        mutex.withLock {
            val updated = _history.value.filterNot { it.packageName == packageName }
            _history.value = updated
            writeToDisk(updated)
        }
    }

    override suspend fun clearAll() = withContext(ioDispatcher) {
        mutex.withLock {
            _history.value = emptyList()
            writeToDisk(emptyList())
        }
    }

    private fun loadFromDisk(): List<NotificationHistoryEntry> {
        if (!historyFile.exists()) return emptyList()
        return runCatching {
            val raw = historyFile.readText()
            if (raw.isBlank()) return@runCatching emptyList()
            json.decodeFromString(ListSerializer(HistoryEntryDto.serializer()), raw)
                .map { dto ->
                    NotificationHistoryEntry(
                        id = dto.id,
                        packageName = dto.packageName,
                        appName = dto.appName,
                        title = dto.title,
                        text = dto.text,
                        timestampMs = dto.timestampMs,
                    )
                }
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(entries: List<NotificationHistoryEntry>) {
        runCatching {
            val dtos = entries.map { item ->
                HistoryEntryDto(
                    id = item.id,
                    packageName = item.packageName,
                    appName = item.appName,
                    title = item.title,
                    text = item.text,
                    timestampMs = item.timestampMs,
                )
            }
            val encoded = json.encodeToString(ListSerializer(HistoryEntryDto.serializer()), dtos)
            val tmpFile = File(appContext.filesDir, "$HISTORY_FILE_NAME.tmp")
            tmpFile.writeText(encoded)
            if (historyFile.exists()) {
                historyFile.delete()
            }
            if (!tmpFile.renameTo(historyFile)) {
                tmpFile.copyTo(historyFile, overwrite = true)
                tmpFile.delete()
            }
        }
    }

    private companion object {
        const val HISTORY_FILE_NAME = "notification_history_v1.json"
    }
}

@Serializable
private data class HistoryEntryDto(
    val id: String = "",
    val packageName: String = "",
    val appName: String = "",
    val title: String = "",
    val text: String = "",
    val timestampMs: Long = 0L,
)
