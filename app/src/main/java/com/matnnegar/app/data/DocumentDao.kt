package com.matnnegar.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLegacyIfAbsent(documents: List<DocumentEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLegacyRevisions(revisions: List<DocumentRevisionEntity>): List<Long>

    @Query("SELECT * FROM document_revisions WHERE documentId = :documentId ORDER BY timestamp DESC LIMIT 50")
    suspend fun revisions(documentId: String): List<DocumentRevisionEntity>

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLegacySettings(settings: List<AppSettingEntity>): List<Long>

    @Query("SELECT * FROM app_settings ORDER BY settingKey")
    suspend fun allSettings(): List<AppSettingEntity>

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun count(): Int
}
