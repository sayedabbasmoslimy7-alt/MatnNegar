package com.matnnegar.app.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class DocumentRepository(private val dao: DocumentDao) {
    fun observeDocuments(): Flow<List<DocumentEntity>> = dao.observeAll()

    suspend fun loadOrCreate(): DocumentEntity =
        dao.latest() ?: createDocument("سند بدون عنوان")

    suspend fun createDocument(title: String = "سند جدید"): DocumentEntity {
        val now = System.currentTimeMillis()
        return DocumentEntity(UUID.randomUUID().toString(), title, "", now).also { dao.upsert(it) }
    }

    /**
     * Durably stores the private working copy without creating a user-visible
     * revision. The external source file is never touched by this operation.
     */
    suspend fun persistWorkingCopy(document: DocumentEntity) {
        dao.upsert(document.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun save(document: DocumentEntity) {
        val saved = document.copy(updatedAt = System.currentTimeMillis())
        dao.saveWithRevision(saved)
    }

    suspend fun find(id: String): DocumentEntity? = dao.findById(id)

    suspend fun deleteDocument(id: String) = dao.deleteDocumentAndRevisions(id)

    suspend fun allDocuments(): List<DocumentEntity> = dao.allDocuments()

    suspend fun searchDocuments(query: String): List<DocumentEntity> =
        if (query.isBlank()) emptyList() else dao.searchDocuments(query.trim())

    suspend fun importLegacyDocuments(documents: List<DocumentEntity>): Int =
        dao.insertLegacyIfAbsent(documents).count { it != -1L }

    suspend fun importLegacyRevisions(revisions: List<DocumentRevisionEntity>): Int =
        dao.insertLegacyRevisions(revisions).count { it != -1L }

    suspend fun revisions(documentId: String): List<DocumentRevisionEntity> = dao.revisions(documentId)

    suspend fun importLegacySettings(settings: List<AppSettingEntity>): Int =
        dao.insertLegacySettings(settings).count { it != -1L }

    suspend fun settings(): List<AppSettingEntity> = dao.allSettings()

    suspend fun saveSetting(key: String, value: String) = dao.upsertSetting(AppSettingEntity(key, value))
}
