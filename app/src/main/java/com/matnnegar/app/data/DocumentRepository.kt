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

    suspend fun save(document: DocumentEntity) {
        val now = System.currentTimeMillis()
        val saved = document.copy(updatedAt = now)
        val latest = dao.latestRevision(document.id)
        val revision = if (latest == null || latest.title != saved.title || latest.body != saved.body) {
            DocumentRevisionEntity(UUID.randomUUID().toString(), saved.id, saved.title, saved.body, now)
        } else null
        dao.saveWithRevision(saved, revision)
    }

    suspend fun find(id: String): DocumentEntity? = dao.findById(id)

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
