package com.uep.classhub.data

import kotlinx.coroutines.flow.Flow

/**
 * Offline source of truth for classes. Room stores classes in a local SQLite database,
 * so every change works without a network connection. Writes are atomic and recorded
 * in the outbox so a future sync adapter can replay them.
 */
class ClassRepository(private val dao: ClassDao) {

    val allClasses: Flow<List<ClassEntity>> = dao.getAll()

    suspend fun save(item: ClassEntity): Long {
        require(item.subject.isNotBlank()) { "Subject is required." }
        return dao.commit(item, System.currentTimeMillis())
    }

    suspend fun shareSubjectColor(subject: String, id: Long, color: Int) {
        if (color == 0) return
        dao.updateSubjectColor(subject, id, color)
    }

    suspend fun delete(item: ClassEntity) {
        dao.remove(item, System.currentTimeMillis())
        PhotoStore.delete(item.professorPhotoPath)
    }
}
