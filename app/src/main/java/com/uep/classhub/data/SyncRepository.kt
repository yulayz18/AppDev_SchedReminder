package com.uep.classhub.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * A future remote API only needs to implement this interface. The app itself stays
 * fully offline: the built-in destination writes the outbox to app-private storage.
 */
interface SyncDestination {
    suspend fun push(payload: String): Result<Unit>
}

class LocalFileSyncDestination(context: Context) : SyncDestination {
    private val file = File(context.applicationContext.filesDir, "classhub-sync-outbox.json")

    override suspend fun push(payload: String): Result<Unit> = runCatching {
        file.writeText(payload)
    }
}

class SyncRepository(
    private val dao: StudentDao,
    private val studentRepository: StudentRepository,
    private val destination: SyncDestination
) {
    val pendingChanges: Flow<List<ChangeLogEntity>> = dao.changeLog()

    suspend fun pendingCount(): Int = dao.pendingChangeCount()

    /** Flushes the outbox to the offline destination, then marks changes as synced. */
    suspend fun syncOffline(): Result<Int> = runCatching {
        val changes = dao.pendingChangesOnce()
        if (changes.isEmpty()) return@runCatching 0

        val payload = BackupJson.encode(studentRepository.snapshot(), changes)
        destination.push(payload).getOrThrow()
        dao.markSynced(changes.map { it.id })
        changes.size
    }

    suspend fun markAllSynced() {
        val ids = dao.pendingChangesOnce().map { it.id }
        if (ids.isNotEmpty()) dao.markSynced(ids)
    }
}
