package com.matnnegar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(document: DocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevision(revision: DocumentRevisionEntity)

    /**
     * Atomically persists the private working copy and its external-file dirty marker.
     * This never writes to the source URI and never creates a history revision.
     */
    @androidx.room.Transaction
    suspend fun persistWorkingCopy(document: DocumentEntity) {
        val updated = document.copy(updatedAt = System.currentTimeMillis())
        upsert(updated)
        upsertSetting(AppSettingEntity("document.file_dirty.${document.id}", "true"))
    }

    @Query("SELECT * FROM document_revisions WHERE documentId = :documentId ORDER BY timestamp DESC LIMIT 1")
    suspend fun latestRevision(documentId: String): DocumentRevisionEntity?

    @Query("DELETE FROM document_revisions WHERE documentId = :documentId AND id NOT IN (SELECT id FROM document_revisions WHERE documentId = :documentId ORDER BY timestamp DESC LIMIT 50)")
    suspend fun trimRevisions(documentId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLegacyIfAbsent(documents: List<DocumentEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLegacyRevisions(revisions: List<DocumentRevisionEntity>): List<Long>

    @Query("SELECT * FROM document_revisions WHERE documentId = :documentId ORDER BY timestamp DESC LIMIT 50")
    suspend fun revisions(documentId: String): List<DocumentRevisionEntity>

    /**
     * Writes an explicit-save revision and the document under one Room transaction.
     * Per-keystroke working-copy persistence uses upsert() and does not create history noise.
     */
    @androidx.room.Transaction
    suspend fun saveWithRevision(document: DocumentEntity) {
        val latest = latestRevision(document.id)
        val changed = latest == null || latest.title != document.title || latest.body != document.body
        upsert(document)
        if (changed) {
            upsertRevision(
                DocumentRevisionEntity(
                    id = UUID.randomUUID().toString(),
                    documentId = document.id,
                    title = document.title,
                    body = document.body,
                    timestamp = document.updatedAt
                )
            )
            trimRevisions(document.id)
        }
    }

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM document_revisions WHERE documentId = :id")
    suspend fun deleteRevisionsForDocument(id: String)

    @androidx.room.Transaction
    suspend fun deleteDocumentAndRevisions(id: String) {
        deleteRevisionsForDocument(id)
        delete(id)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLegacySettings(settings: List<AppSettingEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AppSettingEntity)

    @Query("SELECT * FROM app_settings ORDER BY settingKey")
    suspend fun allSettings(): List<AppSettingEntity>

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    suspend fun allDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE title LIKE '%' || :query || '%' OR body LIKE '%' || :query || '%' ORDER BY updatedAt DESC LIMIT 100")
    suspend fun searchDocuments(query: String): List<DocumentEntity>

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun count(): Int
}
