package com.matnnegar.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned, offline JSON backup. Restore is merge-only: existing IDs are kept,
 * new documents/revisions/settings are imported, and no local data is deleted.
 */
class BackupManager(private val repository: DocumentRepository) {
    suspend fun exportJson(): String {
        val documents = repository.allDocuments()
        val documentArray = JSONArray()
        val revisionArray = JSONArray()
        documents.forEach { document ->
            documentArray.put(
                JSONObject()
                    .put("id", document.id)
                    .put("title", document.title)
                    .put("body", document.body)
                    .put("updatedAt", document.updatedAt)
            )
            repository.revisions(document.id).forEach { revision ->
                revisionArray.put(
                    JSONObject()
                        .put("id", revision.id)
                        .put("documentId", revision.documentId)
                        .put("title", revision.title)
                        .put("body", revision.body)
                        .put("timestamp", revision.timestamp)
                )
            }
        }
        val settingsArray = JSONArray()
        repository.settings().forEach { setting ->
            settingsArray.put(JSONObject().put("key", setting.key).put("value", setting.value))
        }
        return JSONObject()
            .put("format", "MatnNegarBackup")
            .put("formatVersion", FORMAT_VERSION)
            .put("documents", documentArray)
            .put("revisions", revisionArray)
            .put("settings", settingsArray)
            .toString(2)
    }

    suspend fun restoreMerge(json: String): RestoreResult {
        val root = JSONObject(json)
        require(root.optString("format") == "MatnNegarBackup") { "فایل پشتیبان متن‌نگار معتبر نیست." }
        require(root.optInt("formatVersion", -1) == FORMAT_VERSION) { "نسخه فایل پشتیبان پشتیبانی نمی‌شود." }

        val documents = buildList {
            val array = root.optJSONArray("documents") ?: JSONArray()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val id = item.optString("id")
                if (id.isNotBlank()) {
                    add(
                        DocumentEntity(
                            id = id,
                            title = item.optString("title", "بدون عنوان"),
                            body = item.optString("body", ""),
                            updatedAt = item.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        }.distinctBy { it.id }

        val revisions = buildList {
            val array = root.optJSONArray("revisions") ?: JSONArray()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val id = item.optString("id")
                val documentId = item.optString("documentId")
                if (id.isNotBlank() && documentId.isNotBlank()) {
                    add(
                        DocumentRevisionEntity(
                            id = id,
                            documentId = documentId,
                            title = item.optString("title", "بدون عنوان"),
                            body = item.optString("body", ""),
                            timestamp = item.optLong("timestamp", 0L)
                        )
                    )
                }
            }
        }.distinctBy { it.id }

        val settings = buildList {
            val array = root.optJSONArray("settings") ?: JSONArray()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val key = item.optString("key")
                if (key.isNotBlank()) add(AppSettingEntity(key, item.optString("value", "")))
            }
        }.distinctBy { it.key }

        val importedDocuments = repository.importLegacyDocuments(documents)
        val importedRevisions = repository.importLegacyRevisions(revisions)
        val importedSettings = repository.importLegacySettings(settings)
        return RestoreResult(importedDocuments, importedRevisions, importedSettings)
    }

    companion object {
        private const val FORMAT_VERSION = 1
    }
}

data class RestoreResult(
    val documents: Int,
    val revisions: Int,
    val settings: Int
)
