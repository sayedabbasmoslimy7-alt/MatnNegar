package com.matnnegar.app.data

import android.content.Context
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Imports the old SharedPreferences document store into Room.
 * Legacy values are deliberately retained; the migration flag is written only
 * after all rows have been inserted successfully. INSERT IGNORE makes retries safe.
 */
class LegacyDataMigrator(context: Context, private val repository: DocumentRepository) {
    private val prefs = context.getSharedPreferences("matnnegar_local", Context.MODE_PRIVATE)
    private val markerPrefs = context.getSharedPreferences("matnnegar_migration", Context.MODE_PRIVATE)
    private val themePrefs = context.getSharedPreferences("matnnegar_theme", Context.MODE_PRIVATE)
    private val settingsPrefs = context.getSharedPreferences("matnnegar_settings", Context.MODE_PRIVATE)

    suspend fun migrateDocumentsIfNeeded(): Int = withContext(Dispatchers.IO) {
        if (markerPrefs.getBoolean(KEY_DOCUMENTS_MIGRATED, false)) return@withContext 0

        val raw = prefs.getString("documents", null)
        if (raw.isNullOrBlank()) {
            check(markerPrefs.edit().putBoolean(KEY_DOCUMENTS_MIGRATED, true).commit()) {
                "Could not persist legacy migration marker"
            }
            return@withContext 0
        }

        val array = JSONArray(raw)
        val documents = buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                add(
                    DocumentEntity(
                        id = id,
                        title = item.optString("title", "بدون عنوان"),
                        body = item.optString("body", ""),
                        updatedAt = item.optLong("updated", 0L)
                    )
                )
            }
        }.distinctBy { it.id }

        repository.importLegacyDocuments(documents)
        val legacyRevisions = buildList {
            val allRevisions = prefs.all
            documents.forEach { document ->
                val revisionJson = allRevisions["revisions_${document.id}"] as? String ?: return@forEach
                val revisions = JSONArray(revisionJson)
                for (index in 0 until revisions.length()) {
                    val item = revisions.getJSONObject(index)
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    add(
                        DocumentRevisionEntity(
                            id = id,
                            documentId = document.id,
                            title = item.optString("title", document.title),
                            body = item.optString("body", document.body),
                            timestamp = item.optLong("timestamp", document.updatedAt)
                        )
                    )
                }
            }
        }.distinctBy { it.id }
        repository.importLegacyRevisions(legacyRevisions)
        check(markerPrefs.edit().putBoolean(KEY_DOCUMENTS_MIGRATED, true).commit()) {
            "Could not persist legacy migration marker"
        }
        documents.size
    }

    suspend fun migrateSettingsIfNeeded(): Int = withContext(Dispatchers.IO) {
        if (markerPrefs.getBoolean(KEY_SETTINGS_MIGRATED, false)) return@withContext 0

        // SharedPreferences does not persist getter defaults. Import them explicitly
        // so a fresh install upgraded from the legacy app keeps the same behavior.
        val settings = buildList {
            themePrefs.all.forEach { (key, value) ->
                value?.let { add(AppSettingEntity("theme.$key", it.toString())) }
            }
            settingsPrefs.all.forEach { (key, value) ->
                value?.let { add(AppSettingEntity("settings.$key", it.toString())) }
            }

            add(AppSettingEntity("theme.theme", themePrefs.getString("theme", "dark") ?: "dark"))
            add(AppSettingEntity("settings.font_size", settingsPrefs.getFloat("font_size", 14f).toString()))
            add(AppSettingEntity("settings.line_height", settingsPrefs.getFloat("line_height", 1.4f).toString()))
            add(AppSettingEntity("settings.auto_night", settingsPrefs.getBoolean("auto_night", false).toString()))
            add(AppSettingEntity("settings.show_line_numbers", settingsPrefs.getBoolean("show_line_numbers", false).toString()))
        }.distinctBy { it.key }

        repository.importLegacySettings(settings)
        check(markerPrefs.edit().putBoolean(KEY_SETTINGS_MIGRATED, true).commit()) {
            "Could not persist legacy settings migration marker"
        }
        settings.size
    }

    companion object {
        private const val KEY_DOCUMENTS_MIGRATED = "legacy_documents_v1_migrated"
        private const val KEY_SETTINGS_MIGRATED = "legacy_settings_v1_migrated"
    }
}
