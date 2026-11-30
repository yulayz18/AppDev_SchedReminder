package com.uep.classhub.data

import android.content.Context
import android.net.Uri

/** Exports and imports the entire offline dataset as a portable JSON document. */
class BackupRepository(
    private val context: Context,
    private val studentRepository: StudentRepository,
    private val syncRepository: SyncRepository
) {

    suspend fun export(uri: Uri): Result<Int> = runCatching {
        val snapshot = studentRepository.snapshot()
        val json = BackupJson.encode(snapshot)
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Could not write to the selected file.")
        stream.use { it.write(json.toByteArray()) }
        syncRepository.markAllSynced()
        snapshot.count()
    }

    suspend fun import(uri: Uri): Result<Int> = runCatching {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not read the selected file.")
        val json = stream.bufferedReader().use { it.readText() }
        val snapshot = BackupJson.decode(json)
        studentRepository.replaceSnapshot(snapshot)
        snapshot.count()
    }

    private fun StudentSnapshot.count(): Int =
        tasks.size + events.size + attendance.size + grades.size + notes.size + studySessions.size
}
