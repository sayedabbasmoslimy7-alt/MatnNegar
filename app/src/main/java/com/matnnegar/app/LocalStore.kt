package com.matnnegar.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LocalStore(context: Context) {

    private val prefs = context.getSharedPreferences("matnnegar_local", Context.MODE_PRIVATE)
    private val themePrefs = context.getSharedPreferences("matnnegar_theme", Context.MODE_PRIVATE)

    fun documents(): List<TfDocument> = runCatching {
        val arr = JSONArray(prefs.getString("documents", "[]"))
        (0 until arr.length()).map { i ->
            arr.getJSONObject(i).let {
                TfDocument(
                    it.getString("id"),
                    it.getString("title"),
                    it.getString("body"),
                    it.getLong("updated")
                )
            }
        }
    }.getOrDefault(emptyList()).sortedByDescending { it.updated }

    fun document(id: String): TfDocument? = documents().firstOrNull { it.id == id }

    fun saveDocument(doc: TfDocument) {
        val all = documents().filterNot { it.id == doc.id } + doc
        val arr = JSONArray()
        all.forEach { arr.put(docJson(it)) }
        prefs.edit().putString("documents", arr.toString()).apply()
        saveRevision(doc)
    }

    fun deleteDocument(id: String) {
        val all = documents().filterNot { it.id == id }
        val arr = JSONArray()
        all.forEach { arr.put(docJson(it)) }
        prefs.edit().putString("documents", arr.toString()).apply()
    }

    fun newDocument(): TfDocument {
        val doc = TfDocument(UUID.randomUUID().toString(), "سند جدید", "", System.currentTimeMillis())
        saveDocument(doc)
        return doc
    }

    private fun docJson(d: TfDocument) = JSONObject()
        .put("id", d.id).put("title", d.title).put("body", d.body).put("updated", d.updated)

    private fun revKey(docId: String) = "revisions_$docId"

    fun revisions(documentId: String): List<TfRevision> = runCatching {
        val arr = JSONArray(prefs.getString(revKey(documentId), "[]"))
        (0 until arr.length()).map { i ->
            arr.getJSONObject(i).let {
                TfRevision(
                    it.getString("id"), documentId,
                    it.getString("title"), it.getString("body"),
                    it.getLong("timestamp")
                )
            }
        }
    }.getOrDefault(emptyList()).sortedByDescending { it.timestamp }

    private fun saveRevision(doc: TfDocument) {
        val existing = revisions(doc.id)
        val last = existing.firstOrNull()
        if (last != null && last.body == doc.body && last.title == doc.title) return
        val rev = TfRevision(UUID.randomUUID().toString(), doc.id, doc.title, doc.body, System.currentTimeMillis())
        val combined = listOf(rev) + existing.take(49)
        val arr = JSONArray()
        combined.forEach {
            arr.put(JSONObject()
                .put("id", it.id).put("title", it.title)
                .put("body", it.body).put("timestamp", it.timestamp))
        }
        prefs.edit().putString(revKey(doc.id), arr.toString()).apply()
    }

    fun search(query: String): List<SearchHit> {
        if (query.isBlank()) return emptyList()
        val q = query.lowercase()
        val hits = mutableListOf<SearchHit>()
        documents().forEach { doc ->
            val lowerBody = doc.body.lowercase()
            val idx = lowerBody.indexOf(q)
            val titleMatch = doc.title.lowercase().contains(q)
            if (idx >= 0 || titleMatch) {
                val start = maxOf(0, (if (idx >= 0) idx else 0) - 30)
                val end = minOf(doc.body.length, start + 120)
                hits.add(SearchHit(
                    doc.id, doc.title,
                    doc.body.substring(start, end).replace('\n', ' '),
                    if (idx >= 0) idx else 0
                ))
            }
        }
        return hits
    }

    fun loadTheme(): String = themePrefs.getString("theme", "dark") ?: "dark"
    fun saveTheme(key: String) { themePrefs.edit().putString("theme", key).apply() }
}