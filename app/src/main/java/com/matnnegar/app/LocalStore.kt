package com.matnnegar.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LocalStore(context: Context) {

    private val prefs = context.getSharedPreferences("matnnegar_local", Context.MODE_PRIVATE)
    private val themePrefs = context.getSharedPreferences("matnnegar_theme", Context.MODE_PRIVATE)
    private val settingsPrefs = context.getSharedPreferences("matnnegar_settings", Context.MODE_PRIVATE)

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
        prefs.edit().remove(revKey(id)).apply()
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

    fun search(query: String, regex: Boolean = false): List<SearchHit> {
        if (query.isBlank()) return emptyList()
        val hits = mutableListOf<SearchHit>()
        val orTerms = query.split(Regex("\\s+OR\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }.filter { it.isNotEmpty() }
        val useOr = orTerms.size > 1
        val andTerms = if (useOr) emptyList()
        else query.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }

        fun matchDoc(doc: TfDocument, term: String): Int {
            if (regex) {
                val re = runCatching { Regex(term, RegexOption.IGNORE_CASE) }.getOrNull() ?: return -1
                val m = re.find(doc.body)
                return if (m != null) m.range.first else -1
            }
            val idx = doc.body.indexOf(term, ignoreCase = true)
            if (idx >= 0) return idx
            if (doc.title.contains(term, ignoreCase = true)) return 0
            return -1
        }

        documents().forEach { doc ->
            val matched = mutableListOf<Int>()
            if (useOr) {
                for (term in orTerms) {
                    val idx = matchDoc(doc, term)
                    if (idx >= 0) matched.add(idx)
                }
                if (matched.isNotEmpty()) {
                    val pos = matched.minOrNull() ?: 0
                    val start = maxOf(0, pos - 30)
                    val end = minOf(doc.body.length, start + 120)
                    hits.add(SearchHit(doc.id, doc.title, doc.body.substring(start, end).replace('\n', ' '), pos))
                }
            } else {
                var allMatch = true
                for (term in andTerms) {
                    val idx = matchDoc(doc, term)
                    if (idx >= 0) matched.add(idx) else { allMatch = false; break }
                }
                if (allMatch && matched.isNotEmpty()) {
                    val pos = matched.minOrNull() ?: 0
                    val start = maxOf(0, pos - 30)
                    val end = minOf(doc.body.length, start + 120)
                    hits.add(SearchHit(doc.id, doc.title, doc.body.substring(start, end).replace('\n', ' '), pos))
                }
            }
        }
        return hits
    }

    fun loadTheme(): String = themePrefs.getString("theme", "dark") ?: "dark"
    fun saveTheme(key: String) { themePrefs.edit().putString("theme", key).apply() }

    fun loadFontSize(): Float = settingsPrefs.getFloat("font_size", 16f)
    fun saveFontSize(v: Float) { settingsPrefs.edit().putFloat("font_size", v.coerceIn(10f, 40f)).apply() }

    fun loadFontFamily(): String = settingsPrefs.getString("font_family", "vazirmatn") ?: "vazirmatn"
    fun saveFontFamily(v: String) { settingsPrefs.edit().putString("font_family", v).apply() }

    fun loadFontWeight(): String = settingsPrefs.getString("font_weight", "normal") ?: "normal"
    fun saveFontWeight(v: String) { settingsPrefs.edit().putString("font_weight", v).apply() }

    fun loadLineHeight(): Float = settingsPrefs.getFloat("line_height", 1.4f)
    fun saveLineHeight(v: Float) { settingsPrefs.edit().putFloat("line_height", v).apply() }

    fun loadAutoNight(): Boolean = settingsPrefs.getBoolean("auto_night", false)
    fun saveAutoNight(v: Boolean) { settingsPrefs.edit().putBoolean("auto_night", v).apply() }

    fun loadShowLineNumbers(): Boolean = settingsPrefs.getBoolean("show_line_numbers", false)
    fun saveShowLineNumbers(v: Boolean) { settingsPrefs.edit().putBoolean("show_line_numbers", v).apply() }

    fun loadCollapsedBoxIds(docId: String): Set<String> {
        val raw = settingsPrefs.getString("collapsed_$docId", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        }.getOrDefault(emptySet())
    }

    fun saveCollapsedBoxIds(docId: String, ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        settingsPrefs.edit().putString("collapsed_$docId", arr.toString()).apply()
    }

    fun backupJson(): String {
        val root = JSONObject()
        val docs = JSONArray()
        documents().forEach { docs.put(docJson(it)) }
        root.put("documents", docs)
        val revs = JSONObject()
        documents().forEach { doc ->
            val arr = JSONArray()
            revisions(doc.id).forEach { rev ->
                arr.put(JSONObject()
                    .put("id", rev.id).put("title", rev.title)
                    .put("body", rev.body).put("timestamp", rev.timestamp))
            }
            revs.put(doc.id, arr)
        }
        root.put("revisions", revs)
        return root.toString(2)
    }

    fun restoreBackup(json: String, replace: Boolean): Pair<Int, Int> {
        return runCatching {
            val root = JSONObject(json)
            val docsArr = root.optJSONArray("documents") ?: JSONArray()
            val revsObj = root.optJSONObject("revisions") ?: JSONObject()
            val incoming = mutableListOf<TfDocument>()
            for (i in 0 until docsArr.length()) {
                val o = docsArr.getJSONObject(i)
                incoming.add(TfDocument(
                    o.getString("id"), o.getString("title"),
                    o.getString("body"), o.getLong("updated")
                ))
            }
            val current = if (replace) emptyList() else documents()
            val currentIds = current.map { it.id }.toSet()
            val merged = current.toMutableList()
            var added = 0
            var updated = 0
            incoming.forEach { doc ->
                if (doc.id in currentIds) {
                    val idx = merged.indexOfFirst { it.id == doc.id }
                    if (idx >= 0) {
                        val old = merged[idx]
                        if (doc.updated >= old.updated) {
                            merged[idx] = doc
                            updated++
                        }
                    }
                } else {
                    merged.add(doc)
                    added++
                }
            }
            val arr = JSONArray()
            merged.forEach { arr.put(docJson(it)) }
            prefs.edit().putString("documents", arr.toString()).apply()
            incoming.forEach { doc ->
                val revArr = revsObj.optJSONArray(doc.id) ?: return@forEach
                val existing = if (replace) emptyList() else revisions(doc.id)
                val combined = mutableListOf<TfRevision>()
                for (i in 0 until revArr.length()) {
                    val o = revArr.getJSONObject(i)
                    combined.add(TfRevision(
                        o.optString("id", UUID.randomUUID().toString()),
                        doc.id,
                        o.optString("title", doc.title),
                        o.optString("body", doc.body),
                        o.optLong("timestamp", doc.updated)
                    ))
                }
                val all = (combined + existing).distinctBy { it.id }.sortedByDescending { it.timestamp }.take(50)
                val a = JSONArray()
                all.forEach {
                    a.put(JSONObject()
                        .put("id", it.id).put("title", it.title)
                        .put("body", it.body).put("timestamp", it.timestamp))
                }
                prefs.edit().putString(revKey(doc.id), a.toString()).apply()
            }
            added to updated
        }.getOrDefault(0 to 0)
    }
}